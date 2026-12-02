import { createDecipheriv, createHmac, timingSafeEqual } from 'node:crypto'
import { FieldValue, GeoPoint, getFirestore, Timestamp } from 'firebase-admin/firestore'
import { defineSecret } from 'firebase-functions/params'
import { HttpsError, onCall } from 'firebase-functions/v2/https'

const region = 'asia-south1'
const pinKey = defineSecret('BOOKING_PIN_KEY')
const waitMs = 5 * 60_000
const reasons = new Set(['changeOfPlans', 'cannotReach', 'safetyConcern', 'other'])
const terminal = new Set(['completed', 'cancelled', 'noShow'])

function uidOf(auth: { uid: string; token: { firebase?: { sign_in_provider?: string } } } | undefined) {
  if (!auth) throw new HttpsError('unauthenticated', 'Sign in to continue.')
  if (auth.token.firebase?.sign_in_provider !== 'phone') throw new HttpsError('permission-denied', 'A phone account is required.')
  return auth.uid
}
function body(value: unknown, allowed: string[]) {
  if (!value || typeof value !== 'object' || Array.isArray(value) ||
      Object.keys(value).some((key) => !allowed.includes(key))) {
    throw new HttpsError('invalid-argument', 'Unexpected input.')
  }
  return value as Record<string, unknown>
}
function identifier(value: unknown, action = false) {
  if (typeof value !== 'string' || !new RegExp(action ? '^[A-Za-z0-9_-]{16,64}$' : '^[A-Za-z0-9_-]{1,128}$').test(value)) {
    throw new HttpsError('invalid-argument', 'Invalid identifier.')
  }
  return value
}
function millis(value: unknown) { return value instanceof Timestamp ? value.toMillis() : null }
function participant(booking: FirebaseFirestore.DocumentSnapshot, uid: string) {
  if (!booking.exists || uid !== booking.get('passengerId') && uid !== booking.get('driverId')) {
    throw new HttpsError('not-found', 'Booking is unavailable.')
  }
}
function coordinates(point: unknown) {
  if (!(point instanceof GeoPoint)) return null
  return { lat: point.latitude, lng: point.longitude }
}
function view(booking: FirebaseFirestore.DocumentSnapshot, ride: FirebaseFirestore.DocumentSnapshot,
    uid: string, now: number) {
  const locationAt = millis(booking.get('driverLocationAt'))
  return { bookingId: booking.id, requestId: booking.get('requestId'), status: booking.get('status'),
    passengerId: booking.get('passengerId'), driverId: booking.get('driverId'),
    passengerName: ride.get('passengerName') ?? null,
    vehicleRegistration: ride.get('vehicleRegistration') ?? null,
    pickup: coordinates(ride.get('pickup')), destination: coordinates(ride.get('destination')),
    landmark: ride.get('landmark') ?? null, agreedFareMinor: booking.get('agreedFareMinor'),
    receiptStatus: booking.get('receiptStatus') ?? 'outstanding',
    arrivedAt: millis(booking.get('arrivedAt')), startedAt: millis(booking.get('startedAt')),
    completedAt: millis(booking.get('completedAt')), cancelledAt: millis(booking.get('cancelledAt')),
    driverLocation: uid === booking.get('passengerId') && !terminal.has(booking.get('status'))
      ? coordinates(booking.get('driverLocation')) : null,
    driverLocationAt: uid === booking.get('passengerId') && !terminal.has(booking.get('status')) ? locationAt : null,
    trackingFresh: locationAt !== null && locationAt > now - 60_000 && !terminal.has(booking.get('status')),
    serverTime: now }
}

export const getRideBooking = onCall({ region }, async (request) => {
  const uid = uidOf(request.auth), data = body(request.data, ['bookingId'])
  const bookingId = identifier(data.bookingId), db = getFirestore()
  const booking = await db.doc(`rideBookings/${bookingId}`).get()
  participant(booking, uid)
  const ride = await db.doc(`rideRequests/${booking.get('requestId')}`).get()
  if (!ride.exists) throw new HttpsError('not-found', 'Ride is unavailable.')
  return view(booking, ride, uid, Date.now())
})

export const getMyRideBooking = onCall({ region }, async (request) => {
  const uid = uidOf(request.auth), data = body(request.data, ['role'])
  if (data.role !== 'driver' && data.role !== 'passenger') throw new HttpsError('invalid-argument', 'Invalid role.')
  const db = getFirestore()
  let bookingId: string | undefined
  if (data.role === 'passenger') {
    bookingId = (await db.doc(`passengerRideState/${uid}`).get()).get('bookingId') as string | undefined
  } else {
    const duty = await db.doc(`driverDutyState/${uid}`).get()
    const shiftId = duty.get('shiftId') as string | undefined
    bookingId = shiftId ? (await db.doc(`dutyShifts/${shiftId}`).get()).get('activeBookingId') as string | undefined : undefined
    if (!bookingId) {
      const outstanding = await db.collection('rideBookings').where('driverId', '==', uid)
        .where('status', '==', 'completed').where('receiptStatus', '==', 'outstanding').limit(1).get()
      bookingId = outstanding.docs[0]?.id
    }
  }
  if (!bookingId) return { booking: null }
  const booking = await db.doc(`rideBookings/${bookingId}`).get()
  participant(booking, uid)
  const ride = await db.doc(`rideRequests/${booking.get('requestId')}`).get()
  return { booking: view(booking, ride, uid, Date.now()) }
})

export const getRidePickupPin = onCall({ region, secrets: [pinKey] }, async (request) => {
  const uid = uidOf(request.auth), data = body(request.data, ['bookingId'])
  const bookingId = identifier(data.bookingId), db = getFirestore()
  const [booking, secret] = await db.getAll(db.doc(`rideBookings/${bookingId}`),
    db.doc(`privateBookingSecrets/ride_${bookingId}`))
  if (!booking?.exists || booking.get('passengerId') !== uid || terminal.has(booking.get('status')) ||
      !secret?.exists || secret.get('passengerId') !== uid) throw new HttpsError('not-found', 'PIN is unavailable.')
  const key = pinKey.value()
  if (!/^[a-fA-F0-9]{64}$/.test(key)) throw new HttpsError('unavailable', 'Booking secret is unavailable.')
  const decipher = createDecipheriv('aes-256-gcm', Buffer.from(key, 'hex'),
    Buffer.from(secret.get('pinIv'), 'base64'))
  decipher.setAuthTag(Buffer.from(secret.get('pinTag'), 'base64'))
  const pin = Buffer.concat([decipher.update(Buffer.from(secret.get('pinCiphertext'), 'base64')),
    decipher.final()]).toString('utf8')
  return { pin }
})

export const updateRideLocation = onCall({ region }, async (request) => {
  const uid = uidOf(request.auth), data = body(request.data, ['lat', 'lng'])
  const lat = data.lat, lng = data.lng
  if (typeof lat !== 'number' || typeof lng !== 'number' || !Number.isFinite(lat) || !Number.isFinite(lng) ||
      lat < -90 || lat > 90 || lng < -180 || lng > 180) throw new HttpsError('invalid-argument', 'Invalid location.')
  const db = getFirestore(), duty = await db.doc(`driverDutyState/${uid}`).get()
  const shiftId = duty.get('shiftId') as string | undefined
  if (!shiftId) throw new HttpsError('failed-precondition', 'No active assignment.')
  return db.runTransaction(async (tx) => {
    const shift = await tx.get(db.doc(`dutyShifts/${shiftId}`))
    const bookingId = shift.get('activeBookingId') as string | undefined
    if (!bookingId || shift.get('driverId') !== uid) throw new HttpsError('failed-precondition', 'No active assignment.')
    const ref = db.doc(`rideBookings/${bookingId}`), booking = await tx.get(ref)
    if (booking.get('driverId') !== uid || !['assigned', 'arrived', 'underway'].includes(booking.get('status'))) {
      throw new HttpsError('failed-precondition', 'Assignment is no longer active.')
    }
    tx.update(ref, { driverLocation: new GeoPoint(lat, lng), driverLocationAt: Timestamp.now() })
    return { updated: true }
  })
})

export const actOnRideBooking = onCall({ region, secrets: [pinKey] }, async (request) => {
  const uid = uidOf(request.auth)
  const data = body(request.data, ['bookingId', 'actionId', 'operation', 'pin', 'reason', 'paymentMethod', 'takeBreak'])
  const bookingId = identifier(data.bookingId), actionId = identifier(data.actionId, true)
  const operation = data.operation
  if (typeof operation !== 'string' ||
      !['arrive', 'verifyPin', 'noShow', 'cancel', 'complete', 'receivePayment'].includes(operation)) {
    throw new HttpsError('invalid-argument', 'Invalid ride action.')
  }
  if (operation === 'cancel' && !reasons.has(data.reason as string)) throw new HttpsError('invalid-argument', 'Choose a reason.')
  if (operation === 'verifyPin' && (typeof data.pin !== 'string' || !/^\d{4}$/.test(data.pin))) {
    throw new HttpsError('invalid-argument', 'Enter four digits.')
  }
  if (operation === 'receivePayment' && !['cash', 'upi'].includes(data.paymentMethod as string)) {
    throw new HttpsError('invalid-argument', 'Choose cash or UPI.')
  }
  if (data.takeBreak !== undefined && (operation !== 'complete' || typeof data.takeBreak !== 'boolean')) {
    throw new HttpsError('invalid-argument', 'Invalid break choice.')
  }
  const db = getFirestore(), bookingRef = db.doc(`rideBookings/${bookingId}`)
  const receiptRef = db.doc(`actionReceipts/${uid}_${actionId}`)
  return db.runTransaction(async (tx) => {
    const [booking, receipt] = await Promise.all([tx.get(bookingRef), tx.get(receiptRef)])
    participant(booking, uid)
    if (receipt.exists) {
      if (receipt.get('operation') !== `m07_${operation}` || receipt.get('bookingId') !== bookingId ||
          receipt.get('reason') !== (data.reason ?? null) || receipt.get('paymentMethod') !== (data.paymentMethod ?? null) ||
          receipt.get('takeBreak') !== (data.takeBreak ?? null)) {
        throw new HttpsError('already-exists', 'Action ID belongs to another action.')
      }
      return { status: receipt.get('resultStatus'), receipt: true }
    }
    const status = booking.get('status') as string
    const driver = booking.get('driverId') === uid
    const now = Date.now(), at = Timestamp.fromMillis(now)
    if (operation !== 'cancel' && !driver) throw new HttpsError('permission-denied', 'Driver action required.')
    if (operation === 'arrive' && status !== 'assigned' ||
        operation === 'verifyPin' && !['assigned', 'arrived'].includes(status) ||
        operation === 'noShow' && (status !== 'arrived' || now < (millis(booking.get('arrivedAt')) ?? now) + waitMs) ||
        operation === 'cancel' && !['assigned', 'arrived'].includes(status) ||
        operation === 'complete' && status !== 'underway' ||
        operation === 'receivePayment' && (status !== 'completed' || booking.get('receiptStatus') !== 'outstanding')) {
      throw new HttpsError('failed-precondition', 'Ride state changed. Refresh the booking.')
    }
    if (operation === 'verifyPin') {
      const key = pinKey.value()
      if (!/^[a-fA-F0-9]{64}$/.test(key)) throw new HttpsError('unavailable', 'PIN verification is unavailable.')
      const expected = Buffer.from(booking.get('pinHash'), 'hex')
      const actual = Buffer.from(createHmac('sha256', Buffer.from(key, 'hex'))
        .update(`${bookingId}:${data.pin}`).digest('hex'), 'hex')
      if (expected.length !== actual.length || !timingSafeEqual(expected, actual)) {
        throw new HttpsError('failed-precondition', 'Incorrect PIN. Ask the passenger to check it.')
      }
    }
    const next = operation === 'arrive' ? 'arrived' : operation === 'verifyPin' ? 'underway' :
      operation === 'noShow' ? 'noShow' : operation === 'cancel' ? 'cancelled' :
      operation === 'complete' ? 'completed' : status
    const rideRef = db.doc(`rideRequests/${booking.get('requestId')}`)
    const ride = await tx.get(rideRef)
    const shiftId = ride.get('shiftId') as string
    const shiftRef = db.doc(`dutyShifts/${shiftId}`), pointerRef = db.doc(`passengerRideState/${booking.get('passengerId')}`)
    const [shift, pointer] = await Promise.all([tx.get(shiftRef), tx.get(pointerRef)])
    if (operation !== 'receivePayment' && (shift.get('activeBookingId') !== bookingId ||
        pointer.get('bookingId') !== bookingId)) throw new HttpsError('failed-precondition', 'Booking is no longer active.')
    const eventRef = bookingRef.collection('events').doc(actionId)
    const update: Record<string, unknown> = { updatedAt: at }
    if (next !== status) update.status = next
    if (operation === 'arrive') update.arrivedAt = at
    if (operation === 'verifyPin') update.startedAt = at
    if (operation === 'complete') { update.completedAt = at; update.driverLocation = FieldValue.delete() }
    if (operation === 'cancel') { update.cancelledAt = at; update.cancelledBy = uid; update.cancellationReason = data.reason; update.driverLocation = FieldValue.delete() }
    if (operation === 'noShow') { update.noShowAt = at; update.driverLocation = FieldValue.delete() }
    if (operation === 'receivePayment') { update.receiptStatus = 'received'; update.paymentMethod = data.paymentMethod; update.receivedAt = at }
    tx.update(bookingRef, update)
    if (terminal.has(next) && status !== next) {
      tx.update(rideRef, { status: next, updatedAt: at })
      tx.update(pointerRef, { bookingId: FieldValue.delete(), updatedAt: at })
      tx.update(shiftRef, { activeBookingId: FieldValue.delete(),
        status: data.takeBreak === true ? 'break' : 'onDuty', updatedAt: at })
      tx.delete(db.doc(`publicDriverPresence/${booking.get('driverId')}`))
    }
    tx.create(eventRef, { operation, actorId: uid, at, reason: data.reason ?? null,
      paymentMethod: data.paymentMethod ?? null, schemaVersion: 1 })
    tx.create(receiptRef, { uid, actionId, operation: `m07_${operation}`, bookingId,
      reason: data.reason ?? null, paymentMethod: data.paymentMethod ?? null,
      takeBreak: data.takeBreak ?? null, resultStatus: next, status: 'committed',
      createdAt: at, updatedAt: at, schemaVersion: 1 })
    return { status: next, receipt: false }
  })
})

const issueCategories = new Set(['payment', 'noShow', 'conduct', 'pickupRoute', 'other'])

export const createRideIssue = onCall({ region }, async (request) => {
  const uid = uidOf(request.auth)
  const data = body(request.data, ['bookingId', 'actionId', 'category', 'note'])
  const bookingId = identifier(data.bookingId), actionId = identifier(data.actionId, true)
  if (!issueCategories.has(data.category as string)) throw new HttpsError('invalid-argument', 'Choose an issue category.')
  const note = typeof data.note === 'string' ? data.note.trim() : ''
  if (note.length > 500 || /[\p{C}]/u.test(note.replace(/\n/g, ''))) {
    throw new HttpsError('invalid-argument', 'Invalid note.')
  }
  const db = getFirestore(), issueId = `${uid}_${actionId}`
  return db.runTransaction(async (tx) => {
    const booking = await tx.get(db.doc(`rideBookings/${bookingId}`))
    participant(booking, uid)
    const issueRef = db.doc(`issues/${issueId}`)
    const existing = await tx.get(issueRef)
    if (existing.exists) {
      if (existing.get('bookingId') !== bookingId || existing.get('category') !== data.category ||
          existing.get('note') !== note) throw new HttpsError('already-exists', 'Action ID was used for another report.')
      return { issueId, status: existing.get('status') }
    }
    const at = Timestamp.now()
    tx.create(issueRef, { bookingType: 'ride', bookingId, reporterUid: uid,
      category: data.category, note, status: 'open', createdAt: at,
      updatedAt: at, schemaVersion: 1 })
    tx.set(db.doc(`rideIssueState/${bookingId}_${uid}`), { issueId, updatedAt: at })
    return { issueId, status: 'open' }
  })
})

export const getMyRideIssue = onCall({ region }, async (request) => {
  const uid = uidOf(request.auth), data = body(request.data, ['bookingId'])
  const bookingId = identifier(data.bookingId), db = getFirestore()
  const booking = await db.doc(`rideBookings/${bookingId}`).get()
  participant(booking, uid)
  const pointer = await db.doc(`rideIssueState/${bookingId}_${uid}`).get()
  const issueId = pointer.get('issueId') as string | undefined
  if (!issueId) return { issue: null }
  const issue = await db.doc(`issues/${issueId}`).get()
  if (!issue.exists || issue.get('reporterUid') !== uid || issue.get('bookingId') !== bookingId) {
    throw new HttpsError('not-found', 'Issue is unavailable.')
  }
  return { issue: { issueId, category: issue.get('category'), note: issue.get('note'),
    status: issue.get('status'), resolutionNote: issue.get('resolutionNote') ?? null } }
})
