import assert from 'node:assert/strict'
import { randomInt, randomUUID } from 'node:crypto'
import { initializeApp } from 'firebase-admin/app'
import { getFirestore } from 'firebase-admin/firestore'

const project = 'demo-safarsaathi'
const authBase = `http://127.0.0.1:${process.env.M03_AUTH_PORT ?? '19099'}`
const functionBase = `http://127.0.0.1:${process.env.M03_FUNCTIONS_PORT ?? '15001'}/${project}/asia-south1`
process.env.FIRESTORE_EMULATOR_HOST ??= `127.0.0.1:${process.env.M03_FIRESTORE_PORT ?? '18080'}`
process.env.GCLOUD_PROJECT ??= project

async function post(url, body, token) {
  const response = await fetch(url, { method: 'POST', headers: {
    'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}),
  }, body: JSON.stringify(body) })
  return { status: response.status, body: await response.json() }
}
const call = (name, token, data = {}) => post(`${functionBase}/${name}`, { data }, token)
const auth = (action, data) => post(`${authBase}/identitytoolkit.googleapis.com/v1/${action}?key=demo-key`, data)
async function phone() {
  const sent = await auth('accounts:sendVerificationCode', { phoneNumber: `+1650555${randomInt(1000, 9999)}`, recaptchaToken: 'test' })
  assert.equal(sent.status, 200, JSON.stringify(sent.body))
  const codes = await (await fetch(`${authBase}/emulator/v1/projects/${project}/verificationCodes`)).json()
  const sms = codes.verificationCodes.find((item) => item.sessionInfo === sent.body.sessionInfo)
  const signed = await auth('accounts:signInWithPhoneNumber', { sessionInfo: sent.body.sessionInfo, code: sms.code ?? sms.sessionCode })
  assert.equal(signed.status, 200, JSON.stringify(signed.body))
  return signed.body
}

initializeApp({ projectId: project })
const db = getFirestore()
const passenger = await phone()
assert.equal((await call('getM01State', passenger.idToken)).status, 200)
const staff = await auth('accounts:signUp', { email: `m03-${randomUUID()}@example.test`,
  password: 'local-emulator-only-password-12345', returnSecureToken: true })
assert.equal(staff.status, 200, JSON.stringify(staff.body))
const staffToken = staff.body.idToken
assert.equal((await call('listStaffServiceTowns', staffToken)).status, 403)
await db.doc(`accounts/${staff.body.localId}`).set({ accessStatus: 'active', authProvider: 'password' })
await db.doc(`staffAccounts/${staff.body.localId}`).set({ enabled: true, role: 'admin' })
assert.equal((await call('listStaffServiceTowns', passenger.idToken)).status, 403)
assert.equal((await call('listEnabledServiceTowns', staffToken, { service: 'carpool' })).status, 403)

const name = `M03 Synthetic ${randomUUID().slice(0, 8)}`
const boundary = { vertices: [
  { lat: 26.10, lng: 91.70 }, { lat: 26.10, lng: 91.72 },
  { lat: 26.12, lng: 91.72 }, { lat: 26.12, lng: 91.70 },
] }
const payload = { name, boundary, eRickshawEnabled: false, carpoolEnabled: true }
const actionId = randomUUID()
const created = await call('saveServiceTown', staffToken, { ...payload, actionId })
assert.equal(created.status, 200, JSON.stringify(created.body))
const { townId, version } = created.body.result
assert.equal(version, 1)
assert.deepEqual((await call('saveServiceTown', staffToken, { ...payload, actionId })).body.result, { townId, version })
const duplicate = await call('saveServiceTown', staffToken, { ...payload, name: name.toUpperCase(), actionId: randomUUID() })
assert.equal(duplicate.status, 409, JSON.stringify(duplicate.body))
const staffList = await call('listStaffServiceTowns', staffToken)
assert.equal(staffList.status, 200, JSON.stringify(staffList.body))
assert.ok(staffList.body.result.towns.some((town) => town.townId === townId))
const carpool = await call('listEnabledServiceTowns', passenger.idToken, { service: 'carpool' })
assert.equal(carpool.status, 200, JSON.stringify(carpool.body))
assert.ok(carpool.body.result.towns.some((town) => town.townId === townId))
const erickshaw = await call('listEnabledServiceTowns', passenger.idToken, { service: 'eRickshaw' })
assert.equal(erickshaw.status, 200)
assert.ok(!erickshaw.body.result.towns.some((town) => town.townId === townId))
assert.equal((await call('checkPickupServiceArea', passenger.idToken, { lat: 26.11, lng: 91.71 })).body.result.eligible, false)
const stale = await call('saveServiceTown', staffToken, { ...payload, townId, expectedVersion: 999, actionId: randomUUID() })
assert.equal(stale.status, 409)
const crossed = await call('saveServiceTown', staffToken, { ...payload, actionId: randomUUID(), boundary: { vertices: [
  { lat: 26.10, lng: 91.70 }, { lat: 26.12, lng: 91.72 }, { lat: 26.10, lng: 91.72 }, { lat: 26.12, lng: 91.70 },
] } })
assert.equal(crossed.status, 400)
const updated = await call('saveServiceTown', staffToken, { ...payload, townId, expectedVersion: 1,
  eRickshawEnabled: true, carpoolEnabled: false, actionId: randomUUID() })
assert.equal(updated.status, 200, JSON.stringify(updated.body))
assert.equal(updated.body.result.version, 2)
const inside = await call('checkPickupServiceArea', passenger.idToken, { lat: 26.11, lng: 91.71 })
assert.equal(inside.body.result.eligible, true)
assert.ok(inside.body.result.towns.some((town) => town.townId === townId))
assert.equal((await call('checkPickupServiceArea', passenger.idToken, { lat: 26.15, lng: 91.71 })).body.result.eligible, false)
assert.ok(!(await call('listEnabledServiceTowns', passenger.idToken, { service: 'carpool' })).body.result.towns.some((town) => town.townId === townId))
assert.ok((await db.collection('adminAudit').where('targetPath', '==', `serviceTowns/${townId}`).get()).size >= 2)
const direct = await fetch(`http://127.0.0.1:${process.env.M03_FIRESTORE_PORT ?? '18080'}/v1/projects/${project}/databases/(default)/documents/serviceTowns/${townId}`,
  { headers: { Authorization: `Bearer ${passenger.idToken}` } })
assert.equal(direct.status, 403)
console.log('M03 emulator smoke passed: staff access, unique names, versioning, independent services, polygon gate, audit and direct-read denial')
