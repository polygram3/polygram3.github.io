import { createCipheriv, createHmac, randomBytes, randomInt, randomUUID } from 'node:crypto'
import { getFirestore, Timestamp, FieldValue } from 'firebase-admin/firestore'
import { defineSecret } from 'firebase-functions/params'
import { HttpsError, onCall } from 'firebase-functions/v2/https'
import { onSchedule } from 'firebase-functions/v2/scheduler'
import { RtcRole, RtcTokenBuilder } from 'agora-token'

const region = 'asia-south1'
const fareWindowMs = 5 * 60_000
const callGraceMs = 60_000
const heartbeatMs = 45_000
const tokenSeconds = 10 * 60
const agoraCertificate = defineSecret('AGORA_APP_CERTIFICATE')
const agoraCustomerId = defineSecret('AGORA_CUSTOMER_ID')
const agoraCustomerSecret = defineSecret('AGORA_CUSTOMER_SECRET')
const bookingPinKey = defineSecret('BOOKING_PIN_KEY')

function uidOf(auth: { uid: string; token: { firebase?: { sign_in_provider?: string } } } | undefined) {
  if (!auth) throw new HttpsError('unauthenticated', 'Sign in to continue.')
  if (auth.token.firebase?.sign_in_provider !== 'phone') throw new HttpsError('permission-denied', 'A phone account is required.')
  return auth.uid
}
function input(value: unknown, allowed: string[]) {
  if (!value || typeof value !== 'object' || Array.isArray(value) ||
      Object.keys(value).some((key) => !allowed.includes(key))) throw new HttpsError('invalid-argument', 'Unexpected input.')
  return value as Record<string, unknown>
}
function id(value: unknown, name: string, action = false) {
  const pattern = action ? /^[A-Za-z0-9_-]{16,64}$/ : /^[A-Za-z0-9_-]{1,128}$/
  if (typeof value !== 'string' || !pattern.test(value)) throw new HttpsError('invalid-argument', `Invalid ${name}.`)
  return value
}
function ms(value: unknown) { return value instanceof Timestamp ? value.toMillis() : 0 }
function participant(doc: FirebaseFirestore.DocumentSnapshot, uid: string) {
  if (!doc.exists || uid !== doc.get('passengerId') && uid !== doc.get('driverId')) {
    throw new HttpsError('not-found', 'Ride is unavailable.')
  }
}
function callActive(call: FirebaseFirestore.DocumentSnapshot, now: number) {
  return call.exists && !['ended', 'declined'].includes(call.get('status')) &&
    ms(call.get('passengerTokenAt')) > now - tokenSeconds * 1000 &&
    ms(call.get('driverTokenAt')) > now - tokenSeconds * 1000 &&
    ms(call.get('providerVerifiedAt')) > now - heartbeatMs
}
function fareDeadline(ride: FirebaseFirestore.DocumentSnapshot, call: FirebaseFirestore.DocumentSnapshot, now: number) {
  const base = ms(ride.get('acceptedAt')) + fareWindowMs
  if (callActive(call, now)) return null
  const lastConnected = ms(call.get('lastConnectedAt'))
  return Math.max(base, lastConnected && (ride.get('offerVersion') ?? 0) > 0
    ? lastConnected + callGraceMs : 0)
}
function state(ride: FirebaseFirestore.DocumentSnapshot, call: FirebaseFirestore.DocumentSnapshot,
    now: number) {
  const deadline = fareDeadline(ride, call, now)
  const status = ride.get('status') === 'accepted' && deadline !== null && deadline <= now
    ? 'expired' : ride.get('status')
  return { requestId: ride.id, status, passengerId: ride.get('passengerId'), driverId: ride.get('driverId'),
    passengerName: ride.get('passengerName') ?? null, vehicleRegistration: ride.get('vehicleRegistration') ?? null,
    acceptedAt: ms(ride.get('acceptedAt')), fareDeadline: deadline, serverTime: now,
    offerVersion: ride.get('offerVersion') ?? 0, offerAmountMinor: ride.get('offerAmountMinor') ?? null,
    offerProposerId: ride.get('offerProposerId') ?? ride.get('driverId'),
    bookingId: ride.get('bookingId') ?? null,
    callStatus: callActive(call, now) ? 'active' : call.get('status') === 'declined' ? 'declined' :
      call.get('status') === 'ended' ? 'ended' : call.exists &&
      !call.get('lastConnectedAt') && ms(call.get('startedAt')) + heartbeatMs <= now ? 'missed' :
      call.exists ? 'ringing' : 'idle', initiatedBy: call.get('initiatedBy') ?? null,
    callSessionId: call.get('sessionId') ?? null }
}

async function verifiedAgoraPeers(appId: string, channel: string) {
  const customerId = agoraCustomerId.value(), customerSecret = agoraCustomerSecret.value()
  if (!customerId || !customerSecret) throw new HttpsError('unavailable', 'Call verification is unavailable.')
  const authorization = Buffer.from(`${customerId}:${customerSecret}`).toString('base64')
  let response: Response
  try {
    response = await fetch(`https://api.agora.io/dev/v1/channel/user/${encodeURIComponent(appId)}/${encodeURIComponent(channel)}`,
      { headers: { Authorization: `Basic ${authorization}`, Accept: 'application/json' },
        signal: AbortSignal.timeout(5_000) })
  } catch {
    throw new HttpsError('unavailable', 'Could not verify the call.')
  }
  if (!response.ok) throw new HttpsError('unavailable', 'Could not verify the call.')
  const body = await response.json() as { success?: boolean; data?: { mode?: number; users?: number[] } }
  if (body.success !== true || body.data?.mode !== 1) return false
  const users = body.data.users ?? []
  return users.includes(1) && users.includes(2)
}
async function activeAccount(tx: FirebaseFirestore.Transaction, uid: string) {
  const account = await tx.get(getFirestore().doc(`accounts/${uid}`))
  if (account.get('accessStatus') !== 'active') throw new HttpsError('permission-denied', 'Account access is unavailable.')
}

export const getFareAgreement = onCall({ region }, async (request) => {
  const uid = uidOf(request.auth)
  const data = input(request.data, ['requestId'])
  const requestId = id(data.requestId, 'request ID')
  const db = getFirestore(), rideRef = db.doc(`rideRequests/${requestId}`)
  return db.runTransaction(async (tx) => {
    const [ride, call] = await Promise.all([tx.get(rideRef), tx.get(db.doc(`callSessions/ride_${requestId}`))])
    participant(ride, uid)
    await activeAccount(tx, uid)
    const now = Date.now(), result = state(ride, call, now)
    if (result.status === 'expired' && ride.get('status') === 'accepted') {
      const pointerRef = db.doc(`passengerRideState/${ride.get('passengerId')}`)
      const shiftRef = db.doc(`dutyShifts/${ride.get('shiftId')}`)
      const [pointer, shift] = await Promise.all([tx.get(pointerRef), tx.get(shiftRef)])
      const at = Timestamp.fromMillis(now)
      tx.update(rideRef, { status: 'expired', updatedAt: at })
      if (pointer.get('requestId') === requestId) tx.update(pointerRef, { requestId: FieldValue.delete(), updatedAt: at })
      if (shift.get('activeRequestId') === requestId) {
        tx.update(shiftRef, { status: 'onDuty', activeRequestId: FieldValue.delete(), updatedAt: at })
      }
    }
    return result
  })
})

export const getMyM06Booking = onCall({ region }, async (request) => {
  const uid = uidOf(request.auth)
  const data = input(request.data, ['role'])
  if (data.role !== 'passenger' && data.role !== 'driver') {
    throw new HttpsError('invalid-argument', 'Choose a ride role.')
  }
  const db = getFirestore(), account = await db.doc(`accounts/${uid}`).get()
  if (account.get('accessStatus') !== 'active') throw new HttpsError('permission-denied', 'Account access is unavailable.')
  let bookingId: string | undefined
  if (data.role === 'passenger') {
    bookingId = (await db.doc(`passengerRideState/${uid}`).get()).get('bookingId') as string | undefined
  } else {
    const duty = await db.doc(`driverDutyState/${uid}`).get()
    const shiftId = duty.get('shiftId') as string | undefined
    const shift = shiftId ? await db.doc(`dutyShifts/${shiftId}`).get() : null
    bookingId = shift?.get('activeBookingId') as string | undefined
  }
  if (!bookingId) return { agreement: null }
  const booking = await db.doc(`rideBookings/${bookingId}`).get()
  if (!booking.exists || (data.role === 'passenger' ? booking.get('passengerId') : booking.get('driverId')) !== uid) {
    throw new HttpsError('not-found', 'Booking is unavailable.')
  }
  const requestId = booking.get('requestId') as string
  const [ride, call] = await db.getAll(db.doc(`rideRequests/${requestId}`), db.doc(`callSessions/ride_${requestId}`))
  if (!ride || !call) throw new HttpsError('not-found', 'Ride is unavailable.')
  participant(ride, uid)
  return { agreement: { ...state(ride, call, Date.now()), bookingStatus: booking.get('status') } }
})

export const submitFareOffer = onCall({ region }, async (request) => {
  const uid = uidOf(request.auth)
  const data = input(request.data, ['actionId', 'requestId', 'amountMinor', 'expectedVersion'])
  const actionId = id(data.actionId, 'action ID', true), requestId = id(data.requestId, 'request ID')
  const amountMinor = data.amountMinor, expectedVersion = data.expectedVersion
  if (!Number.isSafeInteger(amountMinor) || (amountMinor as number) < 100 ||
      (amountMinor as number) % 100 !== 0 || (amountMinor as number) > 1_000_000_000 ||
      !Number.isSafeInteger(expectedVersion) || (expectedVersion as number) < 0) {
    throw new HttpsError('invalid-argument', 'Enter a valid fare and version.')
  }
  const db = getFirestore(), rideRef = db.doc(`rideRequests/${requestId}`)
  const receiptRef = db.doc(`actionReceipts/${uid}_${actionId}`)
  return db.runTransaction(async (tx) => {
    const [ride, call, receipt] = await Promise.all([tx.get(rideRef),
      tx.get(db.doc(`callSessions/ride_${requestId}`)), tx.get(receiptRef)])
    if (receipt.exists) {
      if (receipt.get('operation') !== 'submitFareOffer' || receipt.get('requestId') !== requestId ||
          receipt.get('amountMinor') !== amountMinor || receipt.get('expectedVersion') !== expectedVersion) {
        throw new HttpsError('already-exists', 'Action ID was used for another offer.')
      }
      return { version: receipt.get('offerVersion'), amountMinor }
    }
    participant(ride, uid)
    await activeAccount(tx, uid)
    const now = Date.now(), deadline = fareDeadline(ride, call, now)
    if (ride.get('status') !== 'accepted' || deadline !== null && deadline <= now ||
        ms(ride.get('acceptedAt')) + fareWindowMs <= now && !callActive(call, now)) {
      throw new HttpsError('failed-precondition', 'Fare negotiation is closed.', { reason: 'fare_closed' })
    }
    const currentVersion = ride.get('offerVersion') ?? 0
    if (uid === ride.get('passengerId') && currentVersion === 0) {
      throw new HttpsError('failed-precondition', 'Wait for the driver’s first fare.')
    }
    if (currentVersion !== expectedVersion) {
      throw new HttpsError('aborted', 'Offer changed. Refresh before revising.', { reason: 'stale_offer', currentVersion })
    }
    const version = currentVersion + 1, at = Timestamp.fromMillis(now)
    const offerRef = rideRef.collection('fareOffers').doc(String(version))
    tx.create(offerRef, { version, amountMinor, proposerId: uid,
      driverId: ride.get('driverId'), proposedAt: at, schemaVersion: 1 })
    tx.update(rideRef, { offerVersion: version, offerAmountMinor: amountMinor,
      offerProposerId: uid, updatedAt: at })
    tx.create(receiptRef, { uid, actionId, operation: 'submitFareOffer', requestId, amountMinor,
      expectedVersion, offerVersion: version, resultRef: offerRef.path, status: 'committed',
      createdAt: at, updatedAt: at, schemaVersion: 1 })
    return { version, amountMinor }
  })
})

export const acceptFareOffer = onCall({ region, secrets: [bookingPinKey] }, async (request) => {
  const uid = uidOf(request.auth)
  const data = input(request.data, ['actionId', 'requestId', 'visibleVersion'])
  const actionId = id(data.actionId, 'action ID', true), requestId = id(data.requestId, 'request ID')
  const visibleVersion = data.visibleVersion
  if (!Number.isSafeInteger(visibleVersion) || (visibleVersion as number) < 1) {
    throw new HttpsError('invalid-argument', 'A current offer is required.')
  }
  const db = getFirestore(), rideRef = db.doc(`rideRequests/${requestId}`)
  const receiptRef = db.doc(`actionReceipts/${uid}_${actionId}`)
  const bookingRef = db.doc(`rideBookings/${requestId}`)
  return db.runTransaction(async (tx) => {
    const [ride, call, receipt] = await Promise.all([tx.get(rideRef),
      tx.get(db.doc(`callSessions/ride_${requestId}`)), tx.get(receiptRef)])
    if (receipt.exists) {
      if (receipt.get('operation') !== 'acceptFareOffer' || receipt.get('requestId') !== requestId ||
          receipt.get('visibleVersion') !== visibleVersion) throw new HttpsError('already-exists', 'Action ID was used for another fare.')
      return { bookingId: receipt.get('bookingId'), version: visibleVersion, status: 'booked' }
    }
    participant(ride, uid)
    await activeAccount(tx, uid)
    const passengerId = ride.get('passengerId') as string
    const driverId = ride.get('driverId') as string
    await activeAccount(tx, uid === passengerId ? driverId : passengerId)
    const rawKey = bookingPinKey.value()
    if (!/^[a-fA-F0-9]{64}$/.test(rawKey)) throw new HttpsError('unavailable', 'Booking secret is unavailable.')
    const key = Buffer.from(rawKey, 'hex')
    const now = Date.now(), deadline = fareDeadline(ride, call, now)
    if (ride.get('status') !== 'accepted' || deadline !== null && deadline <= now) {
      throw new HttpsError('failed-precondition', 'Fare negotiation is closed.', { reason: 'fare_closed' })
    }
    const currentVersion = ride.get('offerVersion') ?? 0
    if ((ride.get('offerProposerId') ?? driverId) === uid) {
      throw new HttpsError('failed-precondition', 'You cannot accept your own fare.')
    }
    if (currentVersion !== visibleVersion) {
      throw new HttpsError('aborted', 'Fare changed. Review the latest offer.',
        { reason: 'offer_revised', currentVersion, amountMinor: ride.get('offerAmountMinor') ?? null })
    }
    const offerRef = rideRef.collection('fareOffers').doc(String(visibleVersion))
    const pointerRef = db.doc(`passengerRideState/${passengerId}`)
    const shiftRef = db.doc(`dutyShifts/${ride.get('shiftId')}`)
    const [offer, pointer, shift] = await Promise.all([tx.get(offerRef), tx.get(pointerRef), tx.get(shiftRef)])
    if (!callActive(call, now) && ms(ride.get('acceptedAt')) + fareWindowMs <= now &&
        ms(offer.get('proposedAt')) > (ms(call.get('endedAt')) || ms(call.get('lastConnectedAt')))) {
      throw new HttpsError('failed-precondition', 'Only the outstanding fare remains open after a call.')
    }
    if (!offer.exists || offer.get('amountMinor') !== ride.get('offerAmountMinor') ||
        (offer.get('proposerId') ?? driverId) !== (ride.get('offerProposerId') ?? driverId) ||
        pointer.get('requestId') !== requestId || shift.get('activeRequestId') !== requestId ||
        shift.get('driverId') !== ride.get('driverId')) {
      throw new HttpsError('failed-precondition', 'Ride state changed. Refresh before confirming.')
    }
    const pin = String(randomInt(0, 10_000)).padStart(4, '0')
    const iv = randomBytes(12), cipher = createCipheriv('aes-256-gcm', key, iv)
    const ciphertext = Buffer.concat([cipher.update(pin, 'utf8'), cipher.final()])
    const pinHash = createHmac('sha256', key).update(`${requestId}:${pin}`).digest('hex')
    const at = Timestamp.fromMillis(now)
    tx.create(bookingRef, { requestId, passengerId, driverId,
      vehicleId: ride.get('vehicleId'), agreedFareMinor: offer.get('amountMinor'),
      acceptedOfferVersion: visibleVersion, status: 'assigned', pinHash,
      receiptStatus: 'outstanding', createdAt: at, updatedAt: at, schemaVersion: 1 })
    const secretRef = db.doc(`privateBookingSecrets/ride_${requestId}`)
    tx.create(secretRef, { bookingType: 'ride', bookingId: requestId, passengerId,
      pinCiphertext: ciphertext.toString('base64'), pinIv: iv.toString('base64'),
      pinTag: cipher.getAuthTag().toString('base64'), keyVersion: 1, createdAt: at, schemaVersion: 1 })
    tx.update(offerRef, { acceptedAt: at })
    tx.update(rideRef, { status: 'booked', bookingId: requestId, updatedAt: at })
    tx.update(pointerRef, { requestId: FieldValue.delete(), bookingId: requestId, updatedAt: at })
    tx.update(shiftRef, { activeRequestId: FieldValue.delete(), activeBookingId: requestId, updatedAt: at })
    tx.create(receiptRef, { uid, actionId, operation: 'acceptFareOffer', requestId,
      visibleVersion, bookingId: requestId, resultRef: bookingRef.path, status: 'committed',
      createdAt: at, updatedAt: at, schemaVersion: 1 })
    return { bookingId: requestId, version: visibleVersion, status: 'booked' }
  })
})

export const issueCallToken = onCall({ region, secrets: [agoraCertificate] }, async (request) => {
  const uid = uidOf(request.auth)
  const data = input(request.data, ['requestId'])
  const requestId = id(data.requestId, 'request ID')
  const db = getFirestore(), rideRef = db.doc(`rideRequests/${requestId}`)
  const callRef = db.doc(`callSessions/ride_${requestId}`)
  const result = await db.runTransaction(async (tx) => {
    const [ride, call] = await Promise.all([tx.get(rideRef), tx.get(callRef)])
    participant(ride, uid)
    await activeAccount(tx, uid)
    const now = Date.now(), deadline = fareDeadline(ride, call, now)
    if (!['accepted', 'booked'].includes(ride.get('status')) ||
        ride.get('status') === 'accepted' && deadline !== null && deadline <= now) {
      throw new HttpsError('failed-precondition', 'Private calling is closed.')
    }
    const appId = process.env.AGORA_APP_ID, certificate = agoraCertificate.value()
    if (!appId || !certificate) throw new HttpsError('unavailable', 'Private calling is unavailable.')
    const at = Timestamp.fromMillis(now)
    const ownTokenField = uid === ride.get('passengerId') ? 'passengerTokenAt' : 'driverTokenAt'
    const newSession = !call.exists || ['ended', 'declined'].includes(call.get('status')) ||
      !call.get('lastConnectedAt') && ms(call.get('startedAt')) + heartbeatMs <= now
    const sessionId = newSession ? randomUUID() : call.get('sessionId') as string
    if (newSession) {
      tx.set(callRef, { contextType: 'ride', contextId: requestId,
        participantUids: [ride.get('passengerId'), ride.get('driverId')], status: 'ringing',
        sessionId, initiatedBy: uid, providerVerifiedAt: null,
        passengerTokenAt: uid === ride.get('passengerId') ? at : null,
        driverTokenAt: uid === ride.get('driverId') ? at : null,
        lastConnectedAt: call.get('lastConnectedAt') ?? null,
        startedAt: at, updatedAt: at, schemaVersion: 1 })
    } else {
      tx.update(callRef, { [ownTokenField]: at, updatedAt: at })
    }
    return { channel: `ride_${requestId}`, rtcUid: uid === ride.get('passengerId') ? 1 : 2,
      appId, certificate, sessionId }
  })
  const token = RtcTokenBuilder.buildTokenWithUid(result.appId, result.certificate, result.channel, result.rtcUid,
    RtcRole.PUBLISHER, tokenSeconds, tokenSeconds)
  return { appId: result.appId, channel: result.channel, rtcUid: result.rtcUid, token,
    sessionId: result.sessionId,
    expiresAt: Date.now() + tokenSeconds * 1000 }
})

export const heartbeatCallSession = onCall({ region, secrets: [agoraCustomerId, agoraCustomerSecret] }, async (request) => {
  const uid = uidOf(request.auth), data = input(request.data, ['requestId', 'sessionId'])
  const requestId = id(data.requestId, 'request ID')
  const sessionId = id(data.sessionId, 'call session ID')
  const db = getFirestore(), rideRef = db.doc(`rideRequests/${requestId}`)
  const callRef = db.doc(`callSessions/ride_${requestId}`)
  const [initialRide, initialCall, initialAccount] = await db.getAll(rideRef, callRef, db.doc(`accounts/${uid}`))
  if (!initialRide || !initialCall || !initialAccount) throw new HttpsError('not-found', 'Call is unavailable.')
  participant(initialRide, uid)
  if (initialAccount.get('accessStatus') !== 'active' || !initialCall.exists ||
      initialCall.get('sessionId') !== sessionId ||
      ['ended', 'declined'].includes(initialCall.get('status'))) {
    throw new HttpsError('failed-precondition', 'Call is closed.')
  }
  const appId = process.env.AGORA_APP_ID
  if (!appId) throw new HttpsError('unavailable', 'Call verification is unavailable.')
  const peersPresent = await verifiedAgoraPeers(appId, `ride_${requestId}`)
  return db.runTransaction(async (tx) => {
    const [ride, call] = await Promise.all([tx.get(rideRef), tx.get(callRef)])
    participant(ride, uid)
    await activeAccount(tx, uid)
    const now = Date.now()
    if (!call.exists || call.get('sessionId') !== sessionId ||
        ['ended', 'declined'].includes(call.get('status')) ||
        !['accepted', 'booked'].includes(ride.get('status'))) {
      throw new HttpsError('failed-precondition', 'Call is closed.')
    }
    const ownTokenField = uid === ride.get('passengerId') ? 'passengerTokenAt' : 'driverTokenAt'
    if (ms(call.get(ownTokenField)) <= now - tokenSeconds * 1000) {
      throw new HttpsError('failed-precondition', 'Call token expired.')
    }
    if (!peersPresent) return { status: callActive(call, now) ? 'active' : 'ringing', serverTime: now }
    const baseDeadline = ms(ride.get('acceptedAt')) + fareWindowMs
    if (ride.get('status') === 'accepted' && now > baseDeadline &&
        !call.get('lastConnectedAt')) throw new HttpsError('failed-precondition', 'Fare call began too late.')
    const at = Timestamp.fromMillis(now)
    tx.update(callRef, { providerVerifiedAt: at, status: 'active', lastConnectedAt: at, updatedAt: at })
    return { status: 'active', serverTime: now }
  })
})

export const closeCallSession = onCall({ region }, async (request) => {
  const uid = uidOf(request.auth), data = input(request.data, ['requestId', 'sessionId', 'disposition'])
  const requestId = id(data.requestId, 'request ID')
  const sessionId = id(data.sessionId, 'call session ID')
  const disposition = data.disposition ?? 'ended'
  if (disposition !== 'ended' && disposition !== 'declined') throw new HttpsError('invalid-argument', 'Invalid call disposition.')
  const db = getFirestore(), rideRef = db.doc(`rideRequests/${requestId}`)
  const callRef = db.doc(`callSessions/ride_${requestId}`)
  return db.runTransaction(async (tx) => {
    const [ride, call] = await Promise.all([tx.get(rideRef), tx.get(callRef)])
    participant(ride, uid)
    await activeAccount(tx, uid)
    if (!call.exists || call.get('sessionId') !== sessionId) {
      throw new HttpsError('failed-precondition', 'Call changed.')
    }
    if (call.get('status') === 'ended' || call.get('status') === 'declined') {
      return { status: call.get('status') }
    }
    if (disposition === 'declined' && callActive(call, Date.now())) {
      throw new HttpsError('failed-precondition', 'Active call cannot be declined.')
    }
    const now = Date.now(), at = Timestamp.fromMillis(now)
    tx.update(callRef, { status: disposition, endedAt: at,
      lastConnectedAt: callActive(call, now) ? at : call.get('lastConnectedAt') ?? null,
      updatedAt: at })
    return { status: disposition }
  })
})

/** Releases abandoned negotiations even when neither participant has the app open. */
export const sweepFareAgreements = onSchedule({ schedule: 'every 1 minutes', region }, async () => {
  const db = getFirestore()
  const cutoff = Timestamp.fromMillis(Date.now() - fareWindowMs)
  const candidates = await db.collection('rideRequests').where('status', '==', 'accepted')
    .where('acceptedAt', '<=', cutoff).orderBy('acceptedAt').limit(500).get()
  for (const candidate of candidates.docs) {
    await db.runTransaction(async (tx) => {
      const rideRef = candidate.ref, callRef = db.doc(`callSessions/ride_${candidate.id}`)
      const [ride, call] = await Promise.all([tx.get(rideRef), tx.get(callRef)])
      const now = Date.now(), deadline = fareDeadline(ride, call, now)
      if (ride.get('status') !== 'accepted' || deadline === null || deadline > now) return
      const pointerRef = db.doc(`passengerRideState/${ride.get('passengerId')}`)
      const shiftRef = db.doc(`dutyShifts/${ride.get('shiftId')}`)
      const [pointer, shift] = await Promise.all([tx.get(pointerRef), tx.get(shiftRef)])
      const at = Timestamp.fromMillis(now)
      tx.update(rideRef, { status: 'expired', updatedAt: at })
      if (pointer.get('requestId') === ride.id) {
        tx.update(pointerRef, { requestId: FieldValue.delete(), updatedAt: at })
      }
      if (shift.get('activeRequestId') === ride.id) {
        tx.update(shiftRef, { status: 'onDuty', activeRequestId: FieldValue.delete(), updatedAt: at })
      }
    })
  }
})
