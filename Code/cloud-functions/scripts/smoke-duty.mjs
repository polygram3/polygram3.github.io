import assert from 'node:assert/strict'
import { randomInt, randomUUID } from 'node:crypto'
import { initializeApp } from 'firebase-admin/app'
import { getFirestore, Timestamp } from 'firebase-admin/firestore'

const project = 'demo-safarsaathi'
const authBase = 'http://127.0.0.1:19099'
const functionsBase = `http://127.0.0.1:15001/${project}/asia-south1`
process.env.FIRESTORE_EMULATOR_HOST ??= '127.0.0.1:18080'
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
  return signed.body
}
initializeApp({ projectId: project })
const db = getFirestore()
const policyRef = db.doc('config/passPolicy')
const previousPolicy = await policyRef.get()
await policyRef.delete()
const vehicleId = `m04-${randomUUID()}`
const townId = `m04-${randomUUID()}`
await db.doc(`serviceTowns/${townId}`).set({ name: 'Synthetic Duty Town', nameKey: `synthetic-${townId}`,
  eRickshawEnabled: true, carpoolEnabled: false, version: 1,
  boundary: { vertices: [{ lat: 26.10, lng: 91.70 }, { lat: 26.10, lng: 91.72 },
    { lat: 26.12, lng: 91.72 }, { lat: 26.12, lng: 91.70 }] } })
await db.doc(`vehicles/${vehicleId}`).set({ type: 'eRickshaw', registrationNumber: 'AS 15 ER 4281' })
async function approvedDriver() {
  const user = await phone()
  assert.equal((await call('getM01State', user.idToken)).status, 200)
  await db.doc(`drivers/${user.localId}`).set({ personStatus: 'approved', licenceExpiry: Timestamp.fromMillis(Date.now() + 86400000) })
  await db.doc(`driverApplications/${user.localId}`).set({ status: 'approved' })
  await db.doc(`driverVehicles/${user.localId}_${vehicleId}`).set({ driverId: user.localId, vehicleId,
    status: 'approved', rcExpiry: Timestamp.fromMillis(Date.now() + 86400000) })
  return user
}
const first = await approvedDriver()
const second = await approvedDriver()
assert.equal((await call('getStaffPassConfiguration', first.idToken)).status, 403)
const staff = await auth('accounts:signUp', { email: `duty-staff-${randomUUID()}@example.test`,
  password: 'local-emulator-only-password-12345', returnSecureToken: true })
assert.equal(staff.status, 200)
assert.equal((await call('getStaffPassConfiguration', staff.body.idToken)).status, 403)
await db.doc(`accounts/${staff.body.localId}`).set({ accessStatus: 'active', authProvider: 'password' })
await db.doc(`staffAccounts/${staff.body.localId}`).set({ enabled: true, role: 'admin' })
assert.equal((await call('getStaffPassConfiguration', staff.body.idToken)).body.result.mode, 'free')
const forbidden = await call('issueFreePass', first.idToken, { actionId: 'short' })
assert.equal(forbidden.status, 400)
const actionId = randomUUID()
const issued = await call('issueFreePass', first.idToken, { actionId })
assert.equal(issued.status, 200, JSON.stringify(issued.body))
const passId = issued.body.result.passId
assert.equal((await call('issueFreePass', first.idToken, { actionId })).body.result.passId, passId)
assert.equal((await call('issueFreePass', first.idToken, { actionId: randomUUID() })).body.result.passId, passId)
const secondPass = await call('issueFreePass', second.idToken, { actionId: randomUUID() })
assert.equal(secondPass.status, 200)
const state = await call('getDriverWorkState', first.idToken)
assert.equal(state.status, 200, JSON.stringify(state.body))
assert.equal(state.body.result.policyMode, 'free')
assert.equal(state.body.result.pass.active, true)
assert.equal(state.body.result.canStartDuty, true)
assert.equal((await call('takeDutyBreak', first.idToken, { actionId: randomUUID() })).body.result.status, 'offDuty')
const where = { lat: 26.11, lng: 91.71 }
const outside = await call('startDutyShift', first.idToken, { actionId: randomUUID(), vehicleId, lat: 26.3, lng: 91.71 })
assert.equal(outside.status, 400)
const started = await call('startDutyShift', first.idToken, { actionId: randomUUID(), vehicleId, ...where })
assert.equal(started.status, 200, JSON.stringify(started.body))
const shiftId = started.body.result.shiftId
const heartbeat = await call('heartbeatDuty', first.idToken, where)
assert.equal(heartbeat.status, 200, JSON.stringify(heartbeat.body))
assert.equal((await call('getDriverWorkState', first.idToken)).body.result.newWorkAvailable, true)
const nearby = await call('listPublicDrivers', second.idToken, { ...where, radiusKm: 3 })
assert.equal(nearby.status, 200, JSON.stringify(nearby.body))
assert.ok(nearby.body.result.markers.some((marker) =>
  marker.driverId === first.localId && marker.vehicleType === 'eRickshaw'))
await db.doc(`publicDriverPresence/${first.localId}`).update({ lastSeenAt: Timestamp.fromMillis(Date.now() - 61_000) })
assert.ok(!(await call('listPublicDrivers', second.idToken, { ...where, radiusKm: 3 })).body.result.markers.some((marker) => marker.driverId === first.localId))
assert.equal((await call('heartbeatDuty', first.idToken, where)).status, 200)
const collision = await call('startDutyShift', second.idToken, { actionId: randomUUID(), vehicleId, ...where })
assert.equal(collision.status, 400)
const paused = await call('takeDutyBreak', first.idToken, { actionId: randomUUID() })
assert.equal(paused.status, 200, JSON.stringify(paused.body))
assert.equal((await call('getDriverWorkState', first.idToken)).body.result.newWorkAvailable, false)
assert.ok(!(await call('listPublicDrivers', second.idToken, { ...where, radiusKm: 3 })).body.result.markers.some((marker) => marker.driverId === first.localId))
const secondStarted = await call('startDutyShift', second.idToken, { actionId: randomUUID(), vehicleId, ...where })
assert.equal(secondStarted.status, 200, JSON.stringify(secondStarted.body))
assert.equal((await call('startDutyShift', first.idToken, { actionId: randomUUID(), vehicleId, ...where })).status, 400)
assert.equal((await call('endDutyShift', second.idToken, { actionId: randomUUID() })).status, 200)
const resumed = await call('startDutyShift', first.idToken, { actionId: randomUUID(), vehicleId, ...where })
assert.equal(resumed.status, 200, JSON.stringify(resumed.body))
assert.equal(resumed.body.result.shiftId, shiftId)
assert.equal(resumed.body.result.endsAt, started.body.result.endsAt)
const ended = await call('endDutyShift', first.idToken, { actionId: randomUUID() })
assert.equal(ended.status, 200, JSON.stringify(ended.body))
await policyRef.set({ mode: 'paid', version: 2, paidActivationApproved: false })
const third = await approvedDriver()
assert.equal((await call('issueFreePass', third.idToken, { actionId: randomUUID() })).status, 400)
assert.equal((await call('getDriverWorkState', first.idToken)).body.result.pass.passId, passId)
assert.equal((await call('getStaffPassConfiguration', staff.body.idToken)).body.result.paidActivationApproved, false)
if (previousPolicy.exists) await policyRef.set(previousPolicy.data())
else await policyRef.delete()
console.log('Free pass and duty emulator smoke passed: issuance, independent clocks, location gate, shared vehicle lock, break, resume, marker removal and paid-mode gate')
