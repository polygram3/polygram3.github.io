import { randomUUID } from 'node:crypto'
import { FieldValue, getFirestore, Timestamp } from 'firebase-admin/firestore'
import { HttpsError, onCall } from 'firebase-functions/v2/https'
import { pointInTownBoundary, type TownBoundary } from './serviceTowns.js'

const region = 'asia-south1'
const passMs = 12 * 60 * 60 * 1000
const shiftMs = 12 * 60 * 60 * 1000
const freshMs = 60 * 1000
type Auth = { uid: string; token: { firebase?: { sign_in_provider?: string } } } | undefined
type Point = { lat: number; lng: number }

function phoneUid(auth: Auth) {
  if (!auth) throw new HttpsError('unauthenticated', 'Sign in to continue.')
  if (auth.token.firebase?.sign_in_provider !== 'phone') throw new HttpsError('permission-denied', 'A phone account is required.')
  return auth.uid
}
function body(value: unknown, keys: string[]): Record<string, unknown> {
  if (!value || typeof value !== 'object' || Array.isArray(value) ||
      Object.keys(value).some((key) => !keys.includes(key))) throw new HttpsError('invalid-argument', 'Unexpected duty input.')
  return value as Record<string, unknown>
}
function id(value: unknown, label: string) {
  const pattern = label === 'action ID' ? /^[A-Za-z0-9_-]{16,64}$/ : /^[A-Za-z0-9_-]{1,128}$/
  if (typeof value !== 'string' || !pattern.test(value)) throw new HttpsError('invalid-argument', `Invalid ${label}.`)
  return value
}
function point(value: unknown): Point {
  const data = body(value, ['lat', 'lng'])
  if (typeof data.lat !== 'number' || typeof data.lng !== 'number' ||
      !Number.isFinite(data.lat) || !Number.isFinite(data.lng) ||
      data.lat < -90 || data.lat > 90 || data.lng < -180 || data.lng > 180) {
    throw new HttpsError('invalid-argument', 'Valid GPS coordinates are required.')
  }
  return { lat: data.lat, lng: data.lng }
}
function expiry(value: unknown): number {
  return value instanceof Timestamp ? value.toMillis() : 0
}
function eligiblePerson(account: FirebaseFirestore.DocumentSnapshot, driver: FirebaseFirestore.DocumentSnapshot,
  application: FirebaseFirestore.DocumentSnapshot, now: number) {
  return account.get('accessStatus') === 'active' && driver.get('personStatus') === 'approved' &&
    application.get('status') === 'approved' && expiry(driver.get('licenceExpiry')) > now &&
    !driver.get('suspensionId')
}
function eligibleVehicle(relation: FirebaseFirestore.DocumentSnapshot, vehicle: FirebaseFirestore.DocumentSnapshot,
  now: number, erickshawOnly = false) {
  const type = vehicle.get('type')
  return relation.get('status') === 'approved' && expiry(relation.get('rcExpiry')) > now &&
    !relation.get('suspensionId') && !vehicle.get('suspensionId') &&
    (erickshawOnly ? type === 'eRickshaw' : type === 'eRickshaw' || type === 'car')
}
async function enabledTownAt(location: Point) {
  const towns = await getFirestore().collection('serviceTowns').where('eRickshawEnabled', '==', true).limit(101).get()
  if (towns.size > 100) throw new HttpsError('resource-exhausted', 'Too many service towns.')
  const match = towns.docs.find((town) => pointInTownBoundary(location, town.get('boundary') as TownBoundary))
  if (!match) throw new HttpsError('failed-precondition', 'GPS position is outside enabled e-rickshaw towns.')
  return match.ref
}
function passView(pass: FirebaseFirestore.DocumentSnapshot | null, now: number) {
  if (!pass?.exists) return null
  return { passId: pass.id, issueMode: pass.get('issueMode'), issuedAt: expiry(pass.get('issuedAt')),
    expiresAt: expiry(pass.get('expiresAt')), active: expiry(pass.get('expiresAt')) > now }
}
function shiftView(shift: FirebaseFirestore.DocumentSnapshot | null, now: number) {
  if (!shift?.exists) return null
  const endsAt = expiry(shift.get('endsAt'))
  return { shiftId: shift.id, vehicleId: shift.get('vehicleId'), status: endsAt <= now ? 'ended' : shift.get('status'),
    activeRequestId: shift.get('activeRequestId') ?? null,
    activeBookingId: shift.get('activeBookingId') ?? null,
    startedAt: expiry(shift.get('startedAt')), endsAt }
}

export const getDriverWorkState = onCall({ region }, async (request) => {
  const uid = phoneUid(request.auth)
  const db = getFirestore()
  const now = Date.now()
  const [account, driver, application, policy, passPointer, dutyPointer, presence, relations] = await Promise.all([
    db.doc(`accounts/${uid}`).get(), db.doc(`drivers/${uid}`).get(),
    db.doc(`driverApplications/${uid}`).get(), db.doc('config/passPolicy').get(),
    db.doc(`driverPassState/${uid}`).get(), db.doc(`driverDutyState/${uid}`).get(),
    db.doc(`publicDriverPresence/${uid}`).get(),
    db.collection('driverVehicles').where('driverId', '==', uid).limit(51).get(),
  ])
  if (relations.size > 50) throw new HttpsError('resource-exhausted', 'Too many vehicles.')
  const [pass, shift, ...vehicles] = await Promise.all([
    passPointer.get('passId') ? db.doc(`passEntitlements/${passPointer.get('passId')}`).get() : Promise.resolve(null),
    dutyPointer.get('shiftId') ? db.doc(`dutyShifts/${dutyPointer.get('shiftId')}`).get() : Promise.resolve(null),
    ...relations.docs.map((relation) => db.doc(`vehicles/${relation.get('vehicleId')}`).get()),
  ])
  const personReady = eligiblePerson(account, driver, application, now)
  const eligibleVehicles = relations.docs.flatMap((relation, index) => {
    const vehicle = vehicles[index]!
    return eligibleVehicle(relation, vehicle, now) ? [{ vehicleId: vehicle.id,
      registrationNumber: vehicle.get('registrationNumber'), type: vehicle.get('type') }] : []
  })
  const passState = passView(pass, now)
  const shiftState = shiftView(shift, now)
  const presenceFresh = shiftState?.status === 'onDuty' && presence.get('shiftId') === shiftState.shiftId &&
    expiry(presence.get('lastSeenAt')) >= now - freshMs
  return { policyMode: policy.get('mode') === 'paid' ? 'paid' : 'free', personReady,
    eligibleVehicles, pass: passState, shift: shiftState,
    canStartDuty: personReady && !!passState?.active && eligibleVehicles.some((vehicle) => vehicle.type === 'eRickshaw'),
    newWorkAvailable: personReady && !!passState?.active && !!presenceFresh &&
      eligibleVehicles.some((vehicle) => vehicle.vehicleId === shiftState?.vehicleId && vehicle.type === 'eRickshaw'),
  }
})

export const issueFreePass = onCall({ region }, async (request) => {
  const uid = phoneUid(request.auth)
  const data = body(request.data, ['actionId'])
  const actionId = id(data.actionId, 'action ID')
  const db = getFirestore()
  const relations = await db.collection('driverVehicles').where('driverId', '==', uid).limit(51).get()
  if (relations.size > 50) throw new HttpsError('resource-exhausted', 'Too many vehicles.')
  const approved = relations.docs.filter((relation) => relation.get('status') === 'approved')
  const vehicleDocs = await Promise.all(approved.map((relation) => db.doc(`vehicles/${relation.get('vehicleId')}`).get()))
  const candidate = approved.find((relation, index) => eligibleVehicle(relation, vehicleDocs[index]!, Date.now()))
  if (!candidate) throw new HttpsError('failed-precondition', 'An approved car or e-rickshaw is required.')
  const accountRef = db.doc(`accounts/${uid}`), driverRef = db.doc(`drivers/${uid}`)
  const applicationRef = db.doc(`driverApplications/${uid}`), policyRef = db.doc('config/passPolicy')
  const pointerRef = db.doc(`driverPassState/${uid}`), receiptRef = db.doc(`actionReceipts/${uid}_${actionId}`)
  const passRef = db.collection('passEntitlements').doc()
  return db.runTransaction(async (tx) => {
    const [account, driver, application, relation, vehicle, policy, pointer, receipt] = await Promise.all([
      tx.get(accountRef), tx.get(driverRef), tx.get(applicationRef), tx.get(candidate.ref),
      tx.get(db.doc(`vehicles/${candidate.get('vehicleId')}`)), tx.get(policyRef), tx.get(pointerRef), tx.get(receiptRef),
    ])
    if (receipt.exists) {
      if (receipt.get('operation') !== 'issueFreePass') throw new HttpsError('already-exists', 'Action ID already used.')
      return { passId: receipt.get('passId'), expiresAt: expiry(receipt.get('expiresAt')) }
    }
    const now = Date.now()
    if (!eligiblePerson(account, driver, application, now) || !eligibleVehicle(relation, vehicle, now)) {
      throw new HttpsError('failed-precondition', 'Driver approval or documents are not current.')
    }
    if (policy.exists && policy.get('mode') !== 'free') throw new HttpsError('failed-precondition', 'Free passes are unavailable in the current mode.')
    const oldPassId = pointer.get('passId') as string | undefined
    const oldPass = oldPassId ? await tx.get(db.doc(`passEntitlements/${oldPassId}`)) : null
    if (oldPass?.exists && expiry(oldPass.get('expiresAt')) > now) {
      const at = Timestamp.fromMillis(now)
      tx.create(receiptRef, { uid, actionId, operation: 'issueFreePass', passId: oldPass.id,
        expiresAt: oldPass.get('expiresAt'), resultRef: oldPass.ref.path,
        status: 'committed', schemaVersion: 1, createdAt: at, updatedAt: at })
      return { passId: oldPass.id, expiresAt: expiry(oldPass.get('expiresAt')) }
    }
    const issuedAt = Timestamp.fromMillis(now), expiresAt = Timestamp.fromMillis(now + passMs)
    tx.create(passRef, { driverId: uid, issueMode: 'free', issuedAt, expiresAt, status: 'active',
      termsSnapshot: { durationSeconds: passMs / 1000, policyVersion: policy.get('version') ?? 1 },
      schemaVersion: 1, createdAt: issuedAt, updatedAt: issuedAt })
    tx.set(pointerRef, { driverId: uid, passId: passRef.id, updatedAt: issuedAt, schemaVersion: 1 })
    tx.create(receiptRef, { uid, actionId, operation: 'issueFreePass', passId: passRef.id, expiresAt,
      resultRef: passRef.path, status: 'committed', schemaVersion: 1, createdAt: issuedAt, updatedAt: issuedAt })
    return { passId: passRef.id, expiresAt: expiresAt.toMillis() }
  })
})

export const startDutyShift = onCall({ region }, async (request) => {
  const uid = phoneUid(request.auth)
  const data = body(request.data, ['actionId', 'vehicleId', 'lat', 'lng'])
  const actionId = id(data.actionId, 'action ID')
  const vehicleId = id(data.vehicleId, 'vehicle ID')
  const location = point({ lat: data.lat, lng: data.lng })
  const townRef = await enabledTownAt(location)
  const db = getFirestore()
  const accountRef = db.doc(`accounts/${uid}`), driverRef = db.doc(`drivers/${uid}`)
  const applicationRef = db.doc(`driverApplications/${uid}`), relationRef = db.doc(`driverVehicles/${uid}_${vehicleId}`)
  const vehicleRef = db.doc(`vehicles/${vehicleId}`), passPointerRef = db.doc(`driverPassState/${uid}`)
  const dutyPointerRef = db.doc(`driverDutyState/${uid}`), lockRef = db.doc(`vehicleDutyLocks/${vehicleId}`)
  const receiptRef = db.doc(`actionReceipts/${uid}_${actionId}`), shiftRef = db.collection('dutyShifts').doc()
  return db.runTransaction(async (tx) => {
    const [account, driver, application, relation, vehicle, passPointer, dutyPointer, lock, town, receipt] = await Promise.all([
      tx.get(accountRef), tx.get(driverRef), tx.get(applicationRef), tx.get(relationRef), tx.get(vehicleRef),
      tx.get(passPointerRef), tx.get(dutyPointerRef), tx.get(lockRef), tx.get(townRef), tx.get(receiptRef),
    ])
    if (receipt.exists) {
      if (receipt.get('operation') !== 'startDutyShift') throw new HttpsError('already-exists', 'Action ID already used.')
      return { shiftId: receipt.get('shiftId'), endsAt: expiry(receipt.get('endsAt')) }
    }
    const now = Date.now()
    if (!eligiblePerson(account, driver, application, now) || !eligibleVehicle(relation, vehicle, now, true)) {
      throw new HttpsError('failed-precondition', 'An approved, current e-rickshaw is required.')
    }
    if (town.get('eRickshawEnabled') !== true || !pointInTownBoundary(location, town.get('boundary') as TownBoundary)) {
      throw new HttpsError('failed-precondition', 'GPS position is outside enabled e-rickshaw towns.')
    }
    const passId = passPointer.get('passId') as string | undefined
    const pass = passId ? await tx.get(db.doc(`passEntitlements/${passId}`)) : null
    if (!pass?.exists || expiry(pass.get('expiresAt')) <= now) throw new HttpsError('failed-precondition', 'A current driver pass is required.')
    const oldShiftId = dutyPointer.get('shiftId') as string | undefined
    const oldShift = oldShiftId ? await tx.get(db.doc(`dutyShifts/${oldShiftId}`)) : null
    if (oldShift?.exists && (oldShift.get('activeRequestId') || oldShift.get('activeBookingId'))) {
      throw new HttpsError('failed-precondition', 'Finish current work before starting another shift.')
    }
    if (oldShift?.exists && expiry(oldShift.get('endsAt')) > now && oldShift.get('status') === 'onDuty') {
      throw new HttpsError('failed-precondition', 'Already on duty. Refresh your status.')
    }
    if (oldShift?.exists && expiry(oldShift.get('endsAt')) > now && oldShift.get('status') === 'break' &&
        oldShift.get('vehicleId') !== vehicleId) throw new HttpsError('failed-precondition', 'End the current shift before changing vehicles.')
    if (lock.exists && lock.get('driverId') !== uid && expiry(lock.get('endsAt')) > now) {
      throw new HttpsError('failed-precondition', 'This e-rickshaw is in use by another driver.')
    }
    const resuming = oldShift?.exists && oldShift.get('status') === 'break' && expiry(oldShift.get('endsAt')) > now
    const activeRef = resuming ? oldShift!.ref : shiftRef
    const endsAt = resuming ? oldShift!.get('endsAt') as Timestamp : Timestamp.fromMillis(now + shiftMs)
    const at = Timestamp.fromMillis(now)
    if (resuming) tx.update(activeRef, { status: 'onDuty', resumedAt: at, updatedAt: at })
    else {
      if (oldShift?.exists && oldShift.get('status') !== 'ended') tx.update(oldShift.ref, { status: 'ended', endedAt: at, updatedAt: at })
      tx.create(activeRef, { driverId: uid, vehicleId, status: 'onDuty', startedAt: at, endsAt,
        schemaVersion: 1, createdAt: at, updatedAt: at })
    }
    tx.set(dutyPointerRef, { driverId: uid, shiftId: activeRef.id, updatedAt: at, schemaVersion: 1 })
    tx.set(lockRef, { driverId: uid, shiftId: activeRef.id, endsAt, updatedAt: at, schemaVersion: 1 })
    tx.create(receiptRef, { uid, actionId, operation: 'startDutyShift', shiftId: activeRef.id, endsAt,
      resultRef: activeRef.path, status: 'committed', schemaVersion: 1, createdAt: at, updatedAt: at })
    return { shiftId: activeRef.id, endsAt: endsAt.toMillis() }
  })
})

export const takeDutyBreak = onCall({ region }, async (request) => {
  const uid = phoneUid(request.auth)
  const data = body(request.data, ['actionId'])
  const actionId = id(data.actionId, 'action ID')
  const db = getFirestore()
  const pointerRef = db.doc(`driverDutyState/${uid}`), receiptRef = db.doc(`actionReceipts/${uid}_${actionId}`)
  return db.runTransaction(async (tx) => {
    const [pointer, receipt] = await Promise.all([tx.get(pointerRef), tx.get(receiptRef)])
    if (receipt.exists) {
      if (receipt.get('operation') !== 'takeDutyBreak') throw new HttpsError('already-exists', 'Action ID already used.')
      return { status: 'break' }
    }
    const shiftId = pointer.get('shiftId') as string | undefined
    if (!shiftId) {
      const at = Timestamp.now()
      tx.delete(db.doc(`publicDriverPresence/${uid}`))
      tx.create(receiptRef, { uid, actionId, operation: 'takeDutyBreak', resultRef: pointerRef.path,
        status: 'committed', schemaVersion: 1, createdAt: at, updatedAt: at })
      return { status: 'offDuty' }
    }
    const shiftRef = db.doc(`dutyShifts/${shiftId}`)
    const shift = await tx.get(shiftRef)
    if (!shift.exists || shift.get('driverId') !== uid) {
      throw new HttpsError('failed-precondition', 'Duty state needs review.')
    }
    if (shift.get('status') !== 'onDuty') {
      const at = Timestamp.now()
      tx.delete(db.doc(`publicDriverPresence/${uid}`))
      tx.create(receiptRef, { uid, actionId, operation: 'takeDutyBreak', resultRef: shiftRef.path,
        status: 'committed', schemaVersion: 1, createdAt: at, updatedAt: at })
      return { status: shift.get('status') === 'break' ? 'break' : 'offDuty' }
    }
    if (shift.get('activeRequestId') || shift.get('activeBookingId')) {
      throw new HttpsError('failed-precondition', 'Finish current work before taking a break.')
    }
    const lockRef = db.doc(`vehicleDutyLocks/${shift.get('vehicleId')}`)
    const lock = await tx.get(lockRef)
    const at = Timestamp.now()
    tx.update(shiftRef, { status: 'break', breakAt: at, updatedAt: at })
    if (lock.get('shiftId') === shiftId) tx.delete(lockRef)
    tx.delete(db.doc(`publicDriverPresence/${uid}`))
    tx.create(receiptRef, { uid, actionId, operation: 'takeDutyBreak', resultRef: shiftRef.path,
      status: 'committed', schemaVersion: 1, createdAt: at, updatedAt: at })
    return { status: 'break' }
  })
})

export const endDutyShift = onCall({ region }, async (request) => {
  const uid = phoneUid(request.auth)
  const data = body(request.data, ['actionId'])
  const actionId = id(data.actionId, 'action ID')
  const db = getFirestore()
  const pointerRef = db.doc(`driverDutyState/${uid}`), receiptRef = db.doc(`actionReceipts/${uid}_${actionId}`)
  return db.runTransaction(async (tx) => {
    const [pointer, receipt] = await Promise.all([tx.get(pointerRef), tx.get(receiptRef)])
    if (receipt.exists) {
      if (receipt.get('operation') !== 'endDutyShift') throw new HttpsError('already-exists', 'Action ID already used.')
      return { status: 'ended' }
    }
    const shiftId = pointer.get('shiftId') as string | undefined
    if (!shiftId) throw new HttpsError('failed-precondition', 'No duty shift.')
    const shiftRef = db.doc(`dutyShifts/${shiftId}`)
    const shift = await tx.get(shiftRef)
    if (!shift.exists || shift.get('driverId') !== uid || shift.get('status') === 'ended') {
      throw new HttpsError('failed-precondition', 'No current duty shift.')
    }
    if (shift.get('activeRequestId') || shift.get('activeBookingId')) {
      throw new HttpsError('failed-precondition', 'Finish current work before ending the shift.')
    }
    const lockRef = db.doc(`vehicleDutyLocks/${shift.get('vehicleId')}`)
    const lock = await tx.get(lockRef)
    const at = Timestamp.now()
    tx.update(shiftRef, { status: 'ended', endedAt: at, updatedAt: at })
    if (lock.get('shiftId') === shiftId) tx.delete(lockRef)
    tx.delete(db.doc(`publicDriverPresence/${uid}`))
    tx.create(receiptRef, { uid, actionId, operation: 'endDutyShift', resultRef: shiftRef.path,
      status: 'committed', schemaVersion: 1, createdAt: at, updatedAt: at })
    return { status: 'ended' }
  })
})

export const heartbeatDuty = onCall({ region }, async (request) => {
  const uid = phoneUid(request.auth)
  const data = body(request.data, ['lat', 'lng'])
  const location = point(data)
  const db = getFirestore()
  const townRef = await enabledTownAt(location).catch(async (error) => {
    await db.doc(`publicDriverPresence/${uid}`).delete()
    throw error
  })
  const current = await db.runTransaction(async (tx) => {
    const [pointer, passPointer, account, driver, application, profile, town] = await Promise.all([
      tx.get(db.doc(`driverDutyState/${uid}`)), tx.get(db.doc(`driverPassState/${uid}`)),
      tx.get(db.doc(`accounts/${uid}`)), tx.get(db.doc(`drivers/${uid}`)),
      tx.get(db.doc(`driverApplications/${uid}`)), tx.get(db.doc(`passengers/${uid}`)), tx.get(townRef),
    ])
    const shiftId = pointer.get('shiftId') as string | undefined
    const passId = passPointer.get('passId') as string | undefined
    const shift = shiftId ? await tx.get(db.doc(`dutyShifts/${shiftId}`)) : null
    const pass = passId ? await tx.get(db.doc(`passEntitlements/${passId}`)) : null
    const vehicleId = shift?.get('vehicleId') as string | undefined
    const relation = vehicleId ? await tx.get(db.doc(`driverVehicles/${uid}_${vehicleId}`)) : null
    const vehicle = vehicleId ? await tx.get(db.doc(`vehicles/${vehicleId}`)) : null
    const now = Date.now()
    const valid = !!shift?.exists && !!pass?.exists && !!relation?.exists && !!vehicle?.exists &&
      shift.get('driverId') === uid && shift.get('status') === 'onDuty' &&
      !shift.get('activeRequestId') && !shift.get('activeBookingId') && expiry(shift.get('endsAt')) > now &&
      expiry(pass.get('expiresAt')) > now && eligiblePerson(account, driver, application, now) &&
      eligibleVehicle(relation, vehicle, now, true) && town.get('eRickshawEnabled') === true &&
      pointInTownBoundary(location, town.get('boundary') as TownBoundary)
    const presenceRef = db.doc(`publicDriverPresence/${uid}`)
    if (!valid) { tx.delete(presenceRef); return false }
    const at = Timestamp.fromMillis(now)
    tx.set(presenceRef, { driverId: uid, shiftId, vehicleId, townId: town.id,
      displayName: profile.get('displayName') ?? 'Driver',
      registrationNumber: vehicle!.get('registrationNumber') ?? '',
      vehicleType: vehicle!.get('type'),
      vehicleBrand: vehicle!.get('brand') ?? null,
      approximateLat: Math.round(location.lat * 1000) / 1000,
      approximateLng: Math.round(location.lng * 1000) / 1000,
      lastSeenAt: at, shiftEndsAt: shift!.get('endsAt'), passExpiresAt: pass!.get('expiresAt'),
      schemaVersion: 1, updatedAt: at })
    return true
  })
  if (!current) throw new HttpsError('failed-precondition', 'Driver is not currently available.')
  return { current: true, freshUntil: Date.now() + freshMs }
})

export const listPublicDrivers = onCall({ region }, async (request) => {
  const uid = phoneUid(request.auth)
  const data = body(request.data, ['lat', 'lng', 'radiusKm'])
  const origin = point({ lat: data.lat, lng: data.lng })
  const account = await getFirestore().doc(`accounts/${uid}`).get()
  if (account.get('accessStatus') !== 'active') throw new HttpsError('permission-denied', 'Account access is unavailable.')
  const radius = data.radiusKm
  if (radius !== 3 && radius !== 5) throw new HttpsError('invalid-argument', 'Choose a 3 km or 5 km radius.')
  const towns = await getFirestore().collection('serviceTowns').where('eRickshawEnabled', '==', true).limit(101).get()
  if (towns.size > 100) throw new HttpsError('resource-exhausted', 'Too many service towns.')
  const matchingTowns = new Set(towns.docs.filter((town) => pointInTownBoundary(origin,
    town.get('boundary') as TownBoundary)).map((town) => town.id))
  if (matchingTowns.size === 0) throw new HttpsError('failed-precondition', 'Pickup is outside enabled e-rickshaw towns.')
  const now = Date.now()
  const snapshot = await getFirestore().collection('publicDriverPresence')
    .where('lastSeenAt', '>=', Timestamp.fromMillis(now - freshMs)).limit(501).get()
  if (snapshot.size > 500) throw new HttpsError('resource-exhausted', 'Too many nearby drivers.')
  const markers = snapshot.docs.flatMap((doc) => {
    if (!matchingTowns.has(doc.get('townId')) ||
        expiry(doc.get('shiftEndsAt')) <= now || expiry(doc.get('passExpiresAt')) <= now) return []
    const lat = doc.get('approximateLat') as number, lng = doc.get('approximateLng') as number
    const radians = Math.PI / 180
    const a = Math.sin((lat - origin.lat) * radians / 2) ** 2 +
      Math.cos(origin.lat * radians) * Math.cos(lat * radians) * Math.sin((lng - origin.lng) * radians / 2) ** 2
    const distanceKm = 6371 * 2 * Math.asin(Math.sqrt(a))
    return distanceKm <= radius ? [{ driverId: doc.id, displayName: doc.get('displayName') ?? 'Driver',
      registrationNumber: doc.get('registrationNumber') ?? '',
      vehicleType: doc.get('vehicleType') ?? 'eRickshaw',
      vehicleBrand: doc.get('vehicleBrand') ?? null,
      lat, lng, approximateDistanceKm: Math.round(distanceKm * 10) / 10,
      lastSeenAt: expiry(doc.get('lastSeenAt')) }] : []
  })
  return { markers }
})

export const getStaffPassConfiguration = onCall({ region }, async (request) => {
  const auth = request.auth
  if (!auth) throw new HttpsError('unauthenticated', 'Sign in to continue.')
  if (auth.token.firebase?.sign_in_provider !== 'password') throw new HttpsError('permission-denied', 'Staff sign-in is required.')
  const db = getFirestore()
  const [account, staff, policy, paidPackage] = await Promise.all([
    db.doc(`accounts/${auth.uid}`).get(), db.doc(`staffAccounts/${auth.uid}`).get(),
    db.doc('config/passPolicy').get(), db.doc('config/paidPackage').get(),
  ])
  if (account.get('accessStatus') !== 'active' || staff.get('enabled') !== true || staff.get('role') !== 'admin') {
    throw new HttpsError('permission-denied', 'Staff access is unavailable.')
  }
  const priceMinor = paidPackage.get('priceMinor')
  const durationSeconds = paidPackage.get('durationSeconds')
  const packageValid = Number.isInteger(priceMinor) && priceMinor > 0 &&
    Number.isInteger(durationSeconds) && durationSeconds > 0 && paidPackage.get('currency') === 'INR'
  return { mode: policy.get('mode') === 'paid' ? 'paid' : 'free',
    version: policy.get('version') ?? 1,
    paidActivationApproved: policy.get('paidActivationApproved') === true,
    package: paidPackage.exists && packageValid ? { priceMinor,
      currency: 'INR', durationSeconds,
      enabled: paidPackage.get('enabled') === true, version: paidPackage.get('version') } : null,
  }
})
