import assert from 'node:assert/strict'
import { randomInt, randomUUID } from 'node:crypto'
import { initializeApp } from 'firebase-admin/app'
import { getFirestore, Timestamp } from 'firebase-admin/firestore'

const project = 'demo-safarsaathi'
const authBase = `http://127.0.0.1:${process.env.M05_AUTH_PORT ?? '9099'}`
const functionsBase = `http://127.0.0.1:${process.env.M05_FUNCTIONS_PORT ?? '5001'}/${project}/asia-south1`
process.env.FIRESTORE_EMULATOR_HOST ??= `127.0.0.1:${process.env.M05_FIRESTORE_PORT ?? '8080'}`
process.env.GCLOUD_PROJECT ??= project
async function post(url, data, token) {
  const response = await fetch(url, { method: 'POST', headers: { 'Content-Type': 'application/json',
    ...(token ? { Authorization: `Bearer ${token}` } : {}) }, body: JSON.stringify(data) })
  return { status: response.status, body: await response.json() }
}
const auth = (name, data) => post(`${authBase}/identitytoolkit.googleapis.com/v1/${name}?key=demo-key`, data)
const call = (name, token, data = {}) => post(`${functionsBase}/${name}`, { data }, token)
async function phone() {
  const sent = await auth('accounts:sendVerificationCode', { phoneNumber: `+1650555${randomInt(1000, 9999)}`, recaptchaToken: 'test' })
  assert.equal(sent.status, 200)
  const codes = await (await fetch(`${authBase}/emulator/v1/projects/${project}/verificationCodes`)).json()
  const sms = codes.verificationCodes.find((item) => item.sessionInfo === sent.body.sessionInfo)
  const signed = await auth('accounts:signInWithPhoneNumber', { sessionInfo: sent.body.sessionInfo, code: sms.code ?? sms.sessionCode })
  assert.equal(signed.status, 200)
  assert.equal((await call('getM01State', signed.body.idToken)).status, 200)
  return signed.body
}
initializeApp({ projectId: project })
const db = getFirestore()
const townId = `m05-${randomUUID()}`
const vehicleId = `m05-${randomUUID()}`
const now = Date.now()
await db.doc(`serviceTowns/${townId}`).set({ name: 'Synthetic M05 Town', nameKey: townId,
  eRickshawEnabled: true, carpoolEnabled: false, version: 1,
  boundary: { vertices: [{ lat: 26.10, lng: 91.70 }, { lat: 26.10, lng: 91.72 },
    { lat: 26.12, lng: 91.72 }, { lat: 26.12, lng: 91.70 }] } })
const driver = await phone(), passenger = await phone(), competitor = await phone()
await db.doc(`passengers/${passenger.localId}`).set({ displayName: 'Meera Das' })
await db.doc(`vehicles/${vehicleId}`).set({ type: 'eRickshaw', registrationNumber: 'AS 15 ER 4281' })
await db.doc(`drivers/${driver.localId}`).set({ personStatus: 'approved', licenceExpiry: Timestamp.fromMillis(now + 86_400_000) })
await db.doc(`driverApplications/${driver.localId}`).set({ status: 'approved' })
await db.doc(`driverVehicles/${driver.localId}_${vehicleId}`).set({ driverId: driver.localId, vehicleId,
  status: 'approved', rcExpiry: Timestamp.fromMillis(now + 86_400_000) })
const passId = `m05-${randomUUID()}`, shiftId = `m05-${randomUUID()}`
await db.doc(`passEntitlements/${passId}`).set({ driverId: driver.localId, status: 'active', expiresAt: Timestamp.fromMillis(now + 86_400_000) })
await db.doc(`driverPassState/${driver.localId}`).set({ passId })
await db.doc(`dutyShifts/${shiftId}`).set({ driverId: driver.localId, vehicleId, status: 'onDuty',
  startedAt: Timestamp.fromMillis(now), endsAt: Timestamp.fromMillis(now + 86_400_000) })
await db.doc(`driverDutyState/${driver.localId}`).set({ shiftId })
const where = { lat: 26.11, lng: 91.71 }
await db.doc(`publicDriverPresence/${driver.localId}`).set({ driverId: driver.localId, shiftId, vehicleId, townId,
  approximateLat: where.lat, approximateLng: where.lng, lastSeenAt: Timestamp.now(),
  shiftEndsAt: Timestamp.fromMillis(now + 86_400_000), passExpiresAt: Timestamp.fromMillis(now + 86_400_000) })
const syntheticToken = `synthetic-m05-token-${randomUUID()}-${randomUUID()}`
assert.equal((await call('registerDriverPushToken', driver.idToken, { token: syntheticToken })).body.result.registered, true)
const registeredTokens = await db.collection('driverPushTokens').where('uid', '==', driver.localId).get()
assert.ok(registeredTokens.docs.some((doc) => doc.get('token') === syntheticToken))
assert.equal((await call('unregisterDriverPushToken', passenger.idToken, { token: syntheticToken })).body.result.registered, false)
assert.ok((await db.collection('driverPushTokens').where('uid', '==', driver.localId).get()).docs
  .some((doc) => doc.get('token') === syntheticToken))
const route = { driverId: driver.localId, pickup: where, destination: { lat: 26.115, lng: 91.715 }, radiusKm: 3 }
assert.equal((await call('createRideRequest', competitor.idToken,
  { ...route, actionId: randomUUID() })).status, 400)
await db.doc(`passengers/${competitor.localId}`).set({ displayName: 'Second Passenger' })
const invalid = await call('createRideRequest', passenger.idToken, { ...route, actionId: randomUUID(),
  destination: { lat: 26.3, lng: 91.715 } })
assert.equal(invalid.status, 400)
const actionId = randomUUID()
const created = await call('createRideRequest', passenger.idToken, { ...route, actionId })
assert.equal(created.status, 200, JSON.stringify(created.body))
const requestId = created.body.result.requestId
assert.equal((await call('getMyRideRequest', passenger.idToken)).body.result.request.requestId, requestId)
const incoming = (await call('listIncomingRideRequests', driver.idToken)).body.result.requests
  .find((item) => item.requestId === requestId)
assert.equal(incoming.passengerName, 'Meera Das')
assert.equal(incoming.vehicleRegistration, 'AS 15 ER 4281')
assert.equal((await call('createRideRequest', passenger.idToken, { ...route, actionId })).body.result.requestId, requestId)
assert.equal((await call('createRideRequest', passenger.idToken, { ...route, actionId,
  destination: { lat: 26.116, lng: 91.716 } })).status, 409)
assert.equal((await call('createRideRequest', passenger.idToken, { ...route, actionId: randomUUID() })).status, 400)
assert.equal((await call('getRideRequest', competitor.idToken, { requestId })).status, 404)
assert.ok((await call('listIncomingRideRequests', driver.idToken)).body.result.requests.some((item) => item.requestId === requestId))
const competitorRequest = await call('createRideRequest', competitor.idToken, { ...route, actionId: randomUUID() })
assert.equal(competitorRequest.status, 200, JSON.stringify(competitorRequest.body))
const accepted = await call('respondRideRequest', driver.idToken,
  { requestId, actionId: randomUUID(), accept: true })
assert.equal(accepted.status, 200, JSON.stringify(accepted.body))
assert.equal(accepted.body.result.status, 'accepted')
for (const token of [passenger.idToken, driver.idToken]) {
  const handoff = await call('getRideRequest', token, { requestId })
  assert.equal(handoff.status, 200, JSON.stringify(handoff.body))
  assert.equal(handoff.body.result.status, 'accepted')
  assert.equal(handoff.body.result.vehicleId, vehicleId)
  assert.ok(handoff.body.result.acceptedAt > 0)
  assert.equal(handoff.body.result.passengerId, passenger.localId)
  assert.equal(handoff.body.result.driverId, driver.localId)
}
assert.equal((await call('createRideRequest', passenger.idToken, { ...route, actionId })).body.result.requestId, requestId)
assert.equal((await db.doc(`dutyShifts/${shiftId}`).get()).get('status'), 'busy')
assert.deepEqual((await call('listIncomingRideRequests', driver.idToken)).body.result.requests, [])
assert.equal((await call('getDriverWorkState', driver.idToken)).body.result.shift.activeRequestId, requestId)
assert.ok(!(await call('listPublicDrivers', competitor.idToken, { ...where, radiusKm: 3 })).body.result.markers
  .some((marker) => marker.driverId === driver.localId))
assert.equal((await call('respondRideRequest', driver.idToken,
  { requestId: competitorRequest.body.result.requestId, actionId: randomUUID(), accept: true })).status, 400)
assert.equal((await call('heartbeatDuty', driver.idToken, where)).status, 400)
assert.equal((await call('cancelRideRequest', passenger.idToken,
  { requestId, actionId: randomUUID(), reason: 'changeOfPlans' })).body.result.status, 'cancelled')
assert.equal((await call('getMyRideRequest', passenger.idToken)).body.result.request, null)
assert.equal((await db.doc(`dutyShifts/${shiftId}`).get()).get('status'), 'onDuty')
assert.equal((await call('heartbeatDuty', driver.idToken, where)).status, 200)
assert.ok((await call('listPublicDrivers', passenger.idToken, { ...where, radiusKm: 3 })).body.result.markers
  .some((marker) => marker.driverId === driver.localId))
const expiringId = competitorRequest.body.result.requestId
await db.doc(`rideRequests/${expiringId}`).update({ acceptBy: Timestamp.fromMillis(Date.now() - 1) })
assert.equal((await call('respondRideRequest', driver.idToken,
  { requestId: expiringId, actionId: randomUUID(), accept: true })).body.result.status, 'expired')
assert.equal((await call('getRideRequest', competitor.idToken, { requestId: expiringId })).body.result.status, 'expired')
assert.equal((await call('getMyRideRequest', competitor.idToken)).body.result.request, null)
const declinedRequest = await call('createRideRequest', competitor.idToken, { ...route, actionId: randomUUID() })
assert.equal(declinedRequest.status, 200)
assert.equal((await call('respondRideRequest', driver.idToken,
  { requestId: declinedRequest.body.result.requestId, actionId: randomUUID(), accept: false })).body.result.status, 'declined')
assert.equal((await call('getMyRideRequest', competitor.idToken)).body.result.request, null)
const timed = await call('createRideRequest', competitor.idToken, { ...route, actionId: randomUUID() })
assert.equal(timed.status, 200, JSON.stringify(timed.body))
await new Promise((resolve) => setTimeout(resolve, Math.max(0, timed.body.result.acceptBy - Date.now() + 1_000)))
assert.equal((await call('getRideRequest', competitor.idToken,
  { requestId: timed.body.result.requestId })).body.result.status, 'expired')
assert.equal((await call('getMyRideRequest', competitor.idToken)).body.result.request, null)
assert.ok(!(await call('listIncomingRideRequests', driver.idToken)).body.result.requests
  .some((item) => item.requestId === timed.body.result.requestId))
assert.equal((await call('unregisterDriverPushToken', driver.idToken, { token: syntheticToken })).body.result.registered, false)
assert.equal((await db.collection('driverPushTokens').where('uid', '==', driver.localId).get()).docs
  .some((doc) => doc.get('token') === syntheticToken), false)
await db.doc(`serviceTowns/${townId}`).delete()
console.log('M05 emulator smoke passed: service area, idempotency, passenger name, selected driver, competing accept, busy release, and actual 45-second expiry')
