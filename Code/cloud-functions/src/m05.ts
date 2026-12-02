import { createHash } from 'node:crypto'
import { GeoPoint, getFirestore, Timestamp, FieldValue } from 'firebase-admin/firestore'
import { HttpsError, onCall } from 'firebase-functions/v2/https'
import { pointInTownBoundary, type TownBoundary } from './serviceTowns.js'

const region = 'asia-south1'
const requestMs = 45_000
const presenceMs = 60_000
type Point = { lat: number; lng: number }

function uidOf(auth: { uid: string; token: { firebase?: { sign_in_provider?: string } } } | undefined) {
  if (!auth) throw new HttpsError('unauthenticated', 'Sign in to continue.')
  if (auth.token.firebase?.sign_in_provider !== 'phone') throw new HttpsError('permission-denied', 'A phone account is required.')
  return auth.uid
}
function input(value: unknown, allowed: string[]) {
  if (!value || typeof value !== 'object' || Array.isArray(value) ||
      Object.keys(value).some((key) => !allowed.includes(key))) throw new HttpsError('invalid-argument', 'Unexpected request input.')
  return value as Record<string, unknown>
}
function id(value: unknown, label: string, action = false) {
  const pattern = action ? /^[A-Za-z0-9_-]{16,64}$/ : /^[A-Za-z0-9_-]{1,128}$/
  if (typeof value !== 'string' || !pattern.test(value)) throw new HttpsError('invalid-argument', `Invalid ${label}.`)
  return value
}
function point(value: unknown): Point {
  const data = input(value, ['lat', 'lng'])
  if (typeof data.lat !== 'number' || typeof data.lng !== 'number' ||
      !Number.isFinite(data.lat) || !Number.isFinite(data.lng) ||
      data.lat < -90 || data.lat > 90 || data.lng < -180 || data.lng > 180) {
    throw new HttpsError('invalid-argument', 'Valid route coordinates are required.')
  }
  return { lat: data.lat, lng: data.lng }
}
function millis(value: unknown) { return value instanceof Timestamp ? value.toMillis() : 0 }
function distanceKm(a: Point, b: Point) {
  const radians = Math.PI / 180
  const delta = Math.sin((a.lat - b.lat) * radians / 2) ** 2 +
    Math.cos(a.lat * radians) * Math.cos(b.lat * radians) * Math.sin((a.lng - b.lng) * radians / 2) ** 2
  return 6371 * 2 * Math.asin(Math.sqrt(delta))
}
function view(doc: FirebaseFirestore.DocumentSnapshot, now: number) {
  const status = doc.get('status') === 'pending' && millis(doc.get('acceptBy')) <= now ? 'expired' : doc.get('status')
  const pickup = doc.get('pickup') as GeoPoint
  const destination = doc.get('destination') as GeoPoint
  return { requestId: doc.id, passengerId: doc.get('passengerId'), driverId: doc.get('driverId'),
    vehicleId: doc.get('vehicleId'), passengerName: doc.get('passengerName') ?? null,
    vehicleRegistration: doc.get('vehicleRegistration') ?? null,
    status, pickup: { lat: pickup.latitude, lng: pickup.longitude },
    destination: { lat: destination.latitude, lng: destination.longitude }, landmark: doc.get('landmark') ?? null,
    createdAt: millis(doc.get('createdAt')), acceptBy: millis(doc.get('acceptBy')),
    acceptedAt: millis(doc.get('acceptedAt')) || null }
}

export const createRideRequest = onCall({ region }, async (request) => {
  const passengerId = uidOf(request.auth)
  const data = input(request.data, ['actionId', 'driverId', 'pickup', 'destination', 'landmark', 'radiusKm'])
  const actionId = id(data.actionId, 'action ID', true)
  const driverId = id(data.driverId, 'driver ID')
  if (driverId === passengerId) throw new HttpsError('invalid-argument', 'Choose another driver.')
  const pickup = point(data.pickup), destination = point(data.destination)
  if (distanceKm(pickup, destination) < 0.05) throw new HttpsError('invalid-argument', 'Choose a distinct destination.')
  const radiusKm = data.radiusKm
  if (radiusKm !== 3 && radiusKm !== 5) throw new HttpsError('invalid-argument', 'Choose a 3 km or 5 km radius.')
  const landmark = data.landmark === undefined ? null : data.landmark
  if (landmark !== null && (typeof landmark !== 'string' || landmark.trim().length > 120 ||
      /[\p{C}]/u.test(landmark))) throw new HttpsError('invalid-argument', 'Invalid landmark.')
  const requestFingerprint = createHash('sha256').update(JSON.stringify({ driverId, pickup, destination,
    landmark: typeof landmark === 'string' ? landmark.trim() : null, radiusKm })).digest('hex')
  const db = getFirestore()
  const receiptRef = db.doc(`actionReceipts/${passengerId}_${actionId}`)
  const existingReceipt = await receiptRef.get()
  if (existingReceipt.exists) {
    if (existingReceipt.get('operation') !== 'createRideRequest' || existingReceipt.get('driverId') !== driverId ||
        existingReceipt.get('requestFingerprint') && existingReceipt.get('requestFingerprint') !== requestFingerprint) {
      throw new HttpsError('already-exists', 'Action ID already used.')
    }
    return { requestId: existingReceipt.get('requestId'), acceptBy: millis(existingReceipt.get('acceptBy')) }
  }
  const presenceRef = db.doc(`publicDriverPresence/${driverId}`)
  const selectedPresence = await presenceRef.get()
  const towns = await db.collection('serviceTowns').where('eRickshawEnabled', '==', true).limit(101).get()
  if (towns.size > 100) throw new HttpsError('resource-exhausted', 'Too many service towns.')
  const pickupTown = towns.docs.find((town) => town.id === selectedPresence.get('townId') &&
    pointInTownBoundary(pickup, town.get('boundary') as TownBoundary))
  const destinationTown = towns.docs.find((town) => pointInTownBoundary(destination, town.get('boundary') as TownBoundary))
  if (!pickupTown || !destinationTown) throw new HttpsError('failed-precondition', 'Both points must be in an enabled service area.')
  const accountRef = db.doc(`accounts/${passengerId}`), driverAccountRef = db.doc(`accounts/${driverId}`)
  const passengerRef = db.doc(`passengers/${passengerId}`)
  const pointerRef = db.doc(`passengerRideState/${passengerId}`)
  const dutyRef = db.doc(`driverDutyState/${driverId}`), passRef = db.doc(`driverPassState/${driverId}`)
  const driverRef = db.doc(`drivers/${driverId}`), applicationRef = db.doc(`driverApplications/${driverId}`)
  const requestRef = db.collection('rideRequests').doc()
  return db.runTransaction(async (tx) => {
    const [account, passenger, driverAccount, pointer, presence, duty, passPointer, driver, application, receipt, pickupArea, destinationArea] = await Promise.all([
      tx.get(accountRef), tx.get(passengerRef), tx.get(driverAccountRef), tx.get(pointerRef), tx.get(presenceRef), tx.get(dutyRef),
      tx.get(passRef), tx.get(driverRef), tx.get(applicationRef), tx.get(receiptRef),
      tx.get(pickupTown.ref), tx.get(destinationTown.ref),
    ])
    if (receipt.exists) {
      if (receipt.get('operation') !== 'createRideRequest' || receipt.get('driverId') !== driverId ||
          receipt.get('requestFingerprint') && receipt.get('requestFingerprint') !== requestFingerprint) {
        throw new HttpsError('already-exists', 'Action ID already used.')
      }
      return { requestId: receipt.get('requestId'), acceptBy: millis(receipt.get('acceptBy')) }
    }
    const now = Date.now()
    if (account.get('accessStatus') !== 'active' || driverAccount.get('accessStatus') !== 'active') {
      throw new HttpsError('permission-denied', 'Account access is unavailable.')
    }
    if (!passenger.exists || typeof passenger.get('displayName') !== 'string' ||
        !passenger.get('displayName').trim()) {
      throw new HttpsError('failed-precondition', 'Complete your passenger name before requesting a ride.')
    }
    if (pickupArea.get('eRickshawEnabled') !== true || destinationArea.get('eRickshawEnabled') !== true ||
        !pointInTownBoundary(pickup, pickupArea.get('boundary') as TownBoundary) ||
        !pointInTownBoundary(destination, destinationArea.get('boundary') as TownBoundary)) {
      throw new HttpsError('failed-precondition', 'Service area changed. Choose the route again.')
    }
    const oldId = pointer.get('requestId') as string | undefined
    const old = oldId ? await tx.get(db.doc(`rideRequests/${oldId}`)) : null
    if (old?.exists && (old.get('status') === 'accepted' || old.get('status') === 'booked' ||
        old.get('status') === 'pending' && millis(old.get('acceptBy')) > now)) {
      throw new HttpsError('failed-precondition', 'Finish your current request before starting another.')
    }
    if (pointer.get('bookingId')) throw new HttpsError('failed-precondition', 'Finish your current ride first.')
    const shiftId = duty.get('shiftId') as string | undefined
    const passId = passPointer.get('passId') as string | undefined
    const shift = shiftId ? await tx.get(db.doc(`dutyShifts/${shiftId}`)) : null
    const pass = passId ? await tx.get(db.doc(`passEntitlements/${passId}`)) : null
    const vehicleId = shift?.get('vehicleId') as string | undefined
    const relation = vehicleId ? await tx.get(db.doc(`driverVehicles/${driverId}_${vehicleId}`)) : null
    const vehicle = vehicleId ? await tx.get(db.doc(`vehicles/${vehicleId}`)) : null
    const location = { lat: presence.get('approximateLat') as number, lng: presence.get('approximateLng') as number }
    if (!shift?.exists || !pass?.exists || !relation?.exists || !vehicle?.exists ||
        shift.get('driverId') !== driverId || shift.get('status') !== 'onDuty' ||
        shift.get('activeRequestId') || shift.get('activeBookingId') ||
        millis(shift.get('endsAt')) <= now || millis(pass.get('expiresAt')) <= now ||
        driver.get('personStatus') !== 'approved' || application.get('status') !== 'approved' ||
        millis(driver.get('licenceExpiry')) <= now || driver.get('suspensionId') ||
        relation.get('status') !== 'approved' || millis(relation.get('rcExpiry')) <= now ||
        relation.get('suspensionId') || vehicle.get('suspensionId') || vehicle.get('type') !== 'eRickshaw' ||
        !presence.exists || presence.get('shiftId') !== shiftId || presence.get('vehicleId') !== vehicleId ||
        presence.get('townId') !== pickupTown.id || millis(presence.get('lastSeenAt')) < now - presenceMs ||
        millis(presence.get('shiftEndsAt')) <= now || millis(presence.get('passExpiresAt')) <= now ||
        !Number.isFinite(location.lat) || !Number.isFinite(location.lng) || distanceKm(pickup, location) > radiusKm) {
      throw new HttpsError('failed-precondition', 'Selected driver is no longer available.')
    }
    const at = Timestamp.fromMillis(now), acceptBy = Timestamp.fromMillis(now + requestMs)
    if (old?.exists && old.get('status') === 'pending') tx.update(old.ref, { status: 'expired', updatedAt: at })
    tx.create(requestRef, { passengerId, driverId, vehicleId, shiftId, pickupTownId: pickupTown.id,
      destinationTownId: destinationTown.id, pickup: new GeoPoint(pickup.lat, pickup.lng),
      destination: new GeoPoint(destination.lat, destination.lng),
      passengerName: passenger.get('displayName') ?? null,
      vehicleRegistration: vehicle.get('registrationNumber') ?? null,
      ...(landmark ? { landmark: (landmark as string).trim() } : {}), status: 'pending',
      createdAt: at, acceptBy, updatedAt: at, schemaVersion: 1 })
    tx.set(pointerRef, { passengerId, requestId: requestRef.id, updatedAt: at, schemaVersion: 1 })
    tx.create(receiptRef, { uid: passengerId, actionId, operation: 'createRideRequest',
      driverId, requestFingerprint, requestId: requestRef.id, acceptBy, resultRef: requestRef.path,
      status: 'committed', createdAt: at, updatedAt: at, schemaVersion: 1 })
    return { requestId: requestRef.id, acceptBy: acceptBy.toMillis() }
  })
})

export const getRideRequest = onCall({ region }, async (request) => {
  const uid = uidOf(request.auth)
  const data = input(request.data, ['requestId'])
  const requestId = id(data.requestId, 'request ID')
  const db = getFirestore(), ref = db.doc(`rideRequests/${requestId}`)
  return db.runTransaction(async (tx) => {
    const doc = await tx.get(ref)
    if (!doc.exists || uid !== doc.get('passengerId') && uid !== doc.get('driverId')) {
      throw new HttpsError('not-found', 'Request is unavailable.')
    }
    const now = Date.now()
    if (doc.get('status') === 'pending' && millis(doc.get('acceptBy')) <= now) {
      const pointerRef = db.doc(`passengerRideState/${doc.get('passengerId')}`)
      const pointer = await tx.get(pointerRef)
      const at = Timestamp.fromMillis(now)
      tx.update(ref, { status: 'expired', updatedAt: at })
      if (pointer.get('requestId') === requestId) tx.update(pointerRef, { requestId: FieldValue.delete(), updatedAt: at })
    }
    return view(doc, now)
  })
})

export const getMyRideRequest = onCall({ region }, async (request) => {
  const passengerId = uidOf(request.auth)
  input(request.data ?? {}, [])
  const db = getFirestore(), pointerRef = db.doc(`passengerRideState/${passengerId}`)
  return db.runTransaction(async (tx) => {
    const pointer = await tx.get(pointerRef)
    const requestId = pointer.get('requestId') as string | undefined
    if (!requestId) return { request: null }
    const ref = db.doc(`rideRequests/${requestId}`)
    const doc = await tx.get(ref)
    if (!doc.exists || doc.get('passengerId') !== passengerId) {
      throw new HttpsError('failed-precondition', 'Request state needs review.')
    }
    const now = Date.now()
    if (doc.get('status') === 'pending' && millis(doc.get('acceptBy')) <= now) {
      const at = Timestamp.fromMillis(now)
      tx.update(ref, { status: 'expired', updatedAt: at })
      tx.update(pointerRef, { requestId: FieldValue.delete(), updatedAt: at })
    }
    return { request: view(doc, now) }
  })
})

export const listIncomingRideRequests = onCall({ region }, async (request) => {
  const driverId = uidOf(request.auth)
  const db = getFirestore()
  const [account, dutyPointer] = await Promise.all([
    db.doc(`accounts/${driverId}`).get(), db.doc(`driverDutyState/${driverId}`).get(),
  ])
  if (account.get('accessStatus') !== 'active') throw new HttpsError('permission-denied', 'Account access is unavailable.')
  const now = Date.now()
  const shiftId = dutyPointer.get('shiftId') as string | undefined
  const shift = shiftId ? await db.doc(`dutyShifts/${shiftId}`).get() : null
  if (!shift?.exists || shift.get('driverId') !== driverId || shift.get('status') !== 'onDuty' ||
      millis(shift.get('endsAt')) <= now) return { requests: [] }
  const docs = await db.collection('rideRequests').where('driverId', '==', driverId)
    .where('status', '==', 'pending').where('acceptBy', '>', Timestamp.fromMillis(now)).limit(51).get()
  if (docs.size > 50) throw new HttpsError('resource-exhausted', 'Too many incoming requests.')
  return { requests: docs.docs.filter((doc) => millis(doc.get('acceptBy')) > now).map((doc) => view(doc, now)) }
})

export const respondRideRequest = onCall({ region }, async (request) => {
  const driverId = uidOf(request.auth)
  const data = input(request.data, ['actionId', 'requestId', 'accept'])
  const actionId = id(data.actionId, 'action ID', true), requestId = id(data.requestId, 'request ID')
  if (typeof data.accept !== 'boolean') throw new HttpsError('invalid-argument', 'Choose accept or decline.')
  const db = getFirestore(), ref = db.doc(`rideRequests/${requestId}`)
  const receiptRef = db.doc(`actionReceipts/${driverId}_${actionId}`)
  return db.runTransaction(async (tx) => {
    const [doc, receipt, account] = await Promise.all([
      tx.get(ref), tx.get(receiptRef), tx.get(db.doc(`accounts/${driverId}`)),
    ])
    if (receipt.exists) {
      if (receipt.get('operation') !== 'respondRideRequest' || receipt.get('requestId') !== requestId ||
          receipt.get('accepted') !== data.accept) throw new HttpsError('already-exists', 'Action ID already used.')
      return { requestId, status: receipt.get('requestStatus') }
    }
    if (!doc.exists || doc.get('driverId') !== driverId) throw new HttpsError('not-found', 'Request is unavailable.')
    const now = Date.now(), at = Timestamp.fromMillis(now)
    const pointerRef = db.doc(`passengerRideState/${doc.get('passengerId')}`)
    const pointer = await tx.get(pointerRef)
    if (doc.get('status') !== 'pending') throw new HttpsError('failed-precondition', 'Request is no longer pending.')
    const expired = millis(doc.get('acceptBy')) <= now
    const accepting = data.accept === true && !expired
    const shiftRef = db.doc(`dutyShifts/${doc.get('shiftId')}`)
    const [shift, presence, passPointer, driver, application] = await Promise.all([
      tx.get(shiftRef), tx.get(db.doc(`publicDriverPresence/${driverId}`)),
      tx.get(db.doc(`driverPassState/${driverId}`)), tx.get(db.doc(`drivers/${driverId}`)),
      tx.get(db.doc(`driverApplications/${driverId}`)),
    ])
    if (accepting) {
      const passId = passPointer.get('passId') as string | undefined
      const pass = passId ? await tx.get(db.doc(`passEntitlements/${passId}`)) : null
      const passengerAccount = await tx.get(db.doc(`accounts/${doc.get('passengerId')}`))
      const relation = await tx.get(db.doc(`driverVehicles/${driverId}_${doc.get('vehicleId')}`))
      const vehicle = await tx.get(db.doc(`vehicles/${doc.get('vehicleId')}`))
      if (account.get('accessStatus') !== 'active' || passengerAccount.get('accessStatus') !== 'active' ||
          !shift.exists || shift.get('driverId') !== driverId ||
          shift.get('status') !== 'onDuty' || shift.get('vehicleId') !== doc.get('vehicleId') ||
          shift.get('activeRequestId') || shift.get('activeBookingId') ||
          millis(shift.get('endsAt')) <= now || !pass?.exists || millis(pass.get('expiresAt')) <= now ||
          driver.get('personStatus') !== 'approved' || application.get('status') !== 'approved' ||
          millis(driver.get('licenceExpiry')) <= now || driver.get('suspensionId') ||
          relation.get('status') !== 'approved' || millis(relation.get('rcExpiry')) <= now ||
          relation.get('suspensionId') || vehicle.get('suspensionId') || vehicle.get('type') !== 'eRickshaw' ||
          !presence.exists || presence.get('shiftId') !== shift.id ||
          millis(presence.get('lastSeenAt')) < now - presenceMs ||
          millis(presence.get('shiftEndsAt')) <= now || millis(presence.get('passExpiresAt')) <= now) {
        throw new HttpsError('failed-precondition', 'Driver is no longer available.')
      }
    }
    const status = expired ? 'expired' : accepting ? 'accepted' : 'declined'
    tx.update(ref, { status, ...(accepting ? { acceptedAt: at } : {}), updatedAt: at })
    if (accepting) {
      tx.update(shiftRef, { status: 'busy', activeRequestId: requestId, updatedAt: at })
      tx.delete(db.doc(`publicDriverPresence/${driverId}`))
    } else if (pointer.get('requestId') === requestId) {
      tx.update(pointerRef, { requestId: FieldValue.delete(), updatedAt: at })
    }
    tx.create(receiptRef, { uid: driverId, actionId, operation: 'respondRideRequest', requestId,
      accepted: data.accept, requestStatus: status, resultRef: ref.path, status: 'committed',
      createdAt: at, updatedAt: at, schemaVersion: 1 })
    return { requestId, status }
  })
})

export const cancelRideRequest = onCall({ region }, async (request) => {
  const uid = uidOf(request.auth)
  const data = input(request.data, ['actionId', 'requestId', 'reason'])
  const actionId = id(data.actionId, 'action ID', true), requestId = id(data.requestId, 'request ID')
  const reason = data.reason
  if (reason !== undefined && !['changeOfPlans', 'cannotReach', 'safetyConcern', 'other'].includes(reason as string)) {
    throw new HttpsError('invalid-argument', 'Choose a cancellation reason.')
  }
  const db = getFirestore(), ref = db.doc(`rideRequests/${requestId}`)
  const receiptRef = db.doc(`actionReceipts/${uid}_${actionId}`)
  return db.runTransaction(async (tx) => {
    const [doc, receipt] = await Promise.all([tx.get(ref), tx.get(receiptRef)])
    if (receipt.exists) {
      if (receipt.get('operation') !== 'cancelRideRequest' || receipt.get('requestId') !== requestId ||
          receipt.get('reason') !== (reason ?? null)) {
        throw new HttpsError('already-exists', 'Action ID already used.')
      }
      return { requestId, status: receipt.get('requestStatus') }
    }
    if (!doc.exists || uid !== doc.get('passengerId') && uid !== doc.get('driverId')) {
      throw new HttpsError('not-found', 'Request is unavailable.')
    }
    if (doc.get('status') !== 'pending' && doc.get('status') !== 'accepted') {
      throw new HttpsError('failed-precondition', 'Request cannot be cancelled.')
    }
    if (doc.get('status') === 'accepted' && reason === undefined) {
      throw new HttpsError('invalid-argument', 'A cancellation reason is required.')
    }
    const pointerRef = db.doc(`passengerRideState/${doc.get('passengerId')}`)
    const shiftRef = db.doc(`dutyShifts/${doc.get('shiftId')}`)
    const [pointer, shift] = await Promise.all([tx.get(pointerRef), tx.get(shiftRef)])
    const now = Date.now(), at = Timestamp.fromMillis(now)
    const status = doc.get('status') === 'pending' && millis(doc.get('acceptBy')) <= now ? 'expired' : 'cancelled'
    tx.update(ref, { status, ...(status === 'cancelled' ? {
      cancellationReason: reason ?? null, cancelledBy: uid, cancelledAt: at } : {}), updatedAt: at })
    if (pointer.get('requestId') === requestId) tx.update(pointerRef, { requestId: FieldValue.delete(), updatedAt: at })
    if (shift.exists && shift.get('activeRequestId') === requestId) {
      tx.update(shiftRef, { status: 'onDuty', activeRequestId: FieldValue.delete(), updatedAt: at })
    }
    tx.create(receiptRef, { uid, actionId, operation: 'cancelRideRequest', requestId, reason: reason ?? null,
      requestStatus: status, resultRef: ref.path, status: 'committed',
      createdAt: at, updatedAt: at, schemaVersion: 1 })
    return { requestId, status }
  })
})
