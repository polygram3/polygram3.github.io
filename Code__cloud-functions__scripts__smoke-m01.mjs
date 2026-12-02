import assert from 'node:assert/strict'
import { randomInt, randomUUID } from 'node:crypto'
import { initializeApp } from 'firebase-admin/app'
import { getFirestore } from 'firebase-admin/firestore'

const project = 'demo-safarsaathi'
const authBase = 'http://127.0.0.1:9099'
const functionsBase = `http://127.0.0.1:5001/${project}/asia-south1`
process.env.FIRESTORE_EMULATOR_HOST ??= '127.0.0.1:8080'
process.env.GCLOUD_PROJECT ??= project

async function json(url, body, token) {
  const response = await fetch(url, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: JSON.stringify(body),
  })
  return { status: response.status, body: await response.json() }
}

async function auth(path, body) {
  return json(`${authBase}/identitytoolkit.googleapis.com/v1/${path}?key=demo-key`, body)
}

async function call(name, token, data = {}) {
  return json(`${functionsBase}/${name}`, { data }, token)
}

const phoneNumber = `+1650555${randomInt(1000, 9999)}`
const sent = await auth('accounts:sendVerificationCode', { phoneNumber, recaptchaToken: 'test' })
assert.equal(sent.status, 200, JSON.stringify(sent.body))
const verificationResponse = await fetch(`${authBase}/emulator/v1/projects/${project}/verificationCodes`)
const verification = await verificationResponse.json()
const sms = verification.verificationCodes.find((item) => item.sessionInfo === sent.body.sessionInfo)
const code = sms?.code ?? sms?.sessionCode
assert.ok(code, 'Auth emulator returned a synthetic SMS code')
const signedIn = await auth('accounts:signInWithPhoneNumber', {
  sessionInfo: sent.body.sessionInfo,
  code,
})
assert.equal(signedIn.status, 200, JSON.stringify(signedIn.body))
const phoneToken = signedIn.body.idToken

const initial = await call('getM01State', phoneToken, { deviceLanguage: 'hi' })
assert.equal(initial.status, 200, JSON.stringify(initial.body))
assert.equal(initial.body.result.displayName, null)
assert.equal(initial.body.result.preferredLanguage, 'hi')
const tooEarlyDriver = await call('startDriverApplication', phoneToken, { actionId: randomUUID() })
assert.equal(tooEarlyDriver.status, 400)

const actionId = randomUUID()
const saved = await call('savePassengerName', phoneToken, { actionId, name: '  Test Passenger  ' })
assert.equal(saved.status, 200, JSON.stringify(saved.body))
assert.equal(saved.body.result.displayName, 'Test Passenger')
const duplicate = await call('savePassengerName', phoneToken, { actionId, name: '  Test Passenger  ' })
assert.equal(duplicate.body.result.displayName, 'Test Passenger')
const language = await call('saveLanguage', phoneToken, { actionId: randomUUID(), language: 'en' })
assert.equal(language.body.result.language, 'en')
const after = await call('getM01State', phoneToken, { deviceLanguage: 'hi' })
assert.equal(after.body.result.displayName, 'Test Passenger')
assert.equal(after.body.result.preferredLanguage, 'en')
const phoneStaff = await call('getStaffAccess', phoneToken)
assert.equal(phoneStaff.status, 403)
const phoneQueue = await call('listDriverApplications', phoneToken)
assert.equal(phoneQueue.status, 403)
const initialDriver = await call('getDriverApplication', phoneToken)
assert.equal(initialDriver.status, 200, JSON.stringify(initialDriver.body))
assert.equal(initialDriver.body.result.status, null)
const noDriverAccess = await call('getDriverAccess', phoneToken)
assert.equal(noDriverAccess.body.result.destination, 'apply')
const driverActionId = randomUUID()
const startedDriver = await call('startDriverApplication', phoneToken, { actionId: driverActionId })
assert.equal(startedDriver.status, 200, JSON.stringify(startedDriver.body))
assert.equal(startedDriver.body.result.status, 'draft')
const retriedDriver = await call('startDriverApplication', phoneToken, { actionId: driverActionId })
assert.equal(retriedDriver.body.result.revision, 1)
const resumedDriver = await call('getDriverApplication', phoneToken)
assert.equal(resumedDriver.body.result.status, 'draft')

const staffEmail = `staff-${randomUUID()}@example.test`
const staffSignedIn = await auth('accounts:signUp', {
  email: staffEmail,
  password: 'local-emulator-only-password-12345',
  returnSecureToken: true,
})
assert.equal(staffSignedIn.status, 200, JSON.stringify(staffSignedIn.body))
const staffToken = staffSignedIn.body.idToken
const denied = await call('getStaffAccess', staffToken)
assert.equal(denied.status, 403)
const deniedQueue = await call('listDriverApplications', staffToken)
assert.equal(deniedQueue.status, 403)
const staffDriver = await call('startDriverApplication', staffToken, { actionId: randomUUID() })
assert.equal(staffDriver.status, 403)
const staffRole = await call('getDriverAccess', staffToken)
assert.equal(staffRole.status, 403)

initializeApp({ projectId: project })
const db = getFirestore()
await db.doc(`accounts/${staffSignedIn.body.localId}`).set({ accessStatus: 'active', authProvider: 'password' })
await db.doc(`staffAccounts/${staffSignedIn.body.localId}`).set({ enabled: true, role: 'admin' })
const allowed = await call('getStaffAccess', staffToken)
assert.equal(allowed.status, 200, JSON.stringify(allowed.body))
assert.equal(allowed.body.result.authorized, true)
const queue = await call('listDriverApplications', staffToken)
assert.equal(queue.status, 200, JSON.stringify(queue.body))
assert.ok(queue.body.result.applications.some((item) => item.driverId === signedIn.body.localId && item.status === 'draft'))

console.log('M01/M02 emulator smoke passed: account setup, driver draft idempotency, and staff queue access gates')
