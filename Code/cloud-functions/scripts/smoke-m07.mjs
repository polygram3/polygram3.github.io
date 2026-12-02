import assert from 'node:assert/strict'
import { randomInt, randomUUID } from 'node:crypto'
import { initializeApp } from 'firebase-admin/app'
import { GeoPoint, getFirestore, Timestamp } from 'firebase-admin/firestore'

const project = 'demo-safarsaathi'
const authBase = 'http://127.0.0.1:9099'
const functionsBase = `http://127.0.0.1:5001/${project}/asia-south1`
process.env.FIRESTORE_EMULATOR_HOST = '127.0.0.1:8080'
process.env.GCLOUD_PROJECT = project
initializeApp({ projectId: project })
const db = getFirestore()

async function post(url, data, token) {
  const response = await fetch(url, { method: 'POST', headers: {
    'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}),
  }, body: JSON.stringify(data) })
  return { status: response.status, body: await response.json() }
}
const auth = (name, data) => post(`${authBase}/identitytoolkit.googleapis.com/v1/${name}?key=demo-key`, data)
const call = (name, token, data = {}) => post(`${functionsBase}/${name}`, { data }, token)
async function phone() {
  const sent = await auth('accounts:sendVerificationCode',
    { phoneNumber: `+1650555${randomInt(1000, 9999)}`, recaptchaToken: 'test' })
  assert.equal(sent.status, 200)
  const codes = await (await fetch(`${authBase}/emulator/v1/projects/${project}/verificationCodes`)).json()
  const sms = codes.verificationCodes.find((item) => item.sessionInfo === sent.body.sessionInfo)
  const signed = await auth('accounts:signInWithPhoneNumber',
    { sessionInfo: sent.body.sessionInfo, code: sms.code ?? sms.sessionCode })
  assert.equal(signed.status, 200)
  assert.equal((await call('getM01State', signed.body.idToken)).status, 200)
  return signed.body
}
const driver = await phone(), passenger = await phone(), outsider = await phone()

async function booked() {
  const bookingId = `m07-${randomUUID()}`, shiftId = `m07-${randomUUID()}`
  await db.doc(`rideRequests/${bookingId}`).set({ passengerId: passenger.localId,
    driverId: driver.localId, shiftId, vehicleId: `vehicle-${bookingId}`,
    passengerName: 'Synthetic Passenger', vehicleRegistration: 'AS 01 TEST',
    pickup: new GeoPoint(26.14, 91.73), destination: new GeoPoint(26.16, 91.76),
    status: 'accepted', acceptedAt: Timestamp.now() })
  await db.doc(`passengerRideState/${passenger.localId}`).set({ requestId: bookingId })
  await db.doc(`dutyShifts/${shiftId}`).set({ driverId: driver.localId,
    activeRequestId: bookingId, status: 'busy' })
  await db.doc(`driverDutyState/${driver.localId}`).set({ shiftId })
  assert.equal((await call('submitFareOffer', driver.idToken,
    { requestId: bookingId, amountMinor: 18_000, expectedVersion: 0,
      actionId: randomUUID() })).status, 200)
  const accepted = await call('acceptFareOffer', passenger.idToken,
    { requestId: bookingId, visibleVersion: 1, actionId: randomUUID() })
  assert.equal(accepted.status, 200, JSON.stringify(accepted.body))
  return { bookingId, shiftId }
}

const first = await booked(), bookingId = first.bookingId
const action = (operation, fields = {}) => ({ bookingId, actionId: randomUUID(), operation, ...fields })
assert.equal((await call('getRideBooking', outsider.idToken, { bookingId })).status, 404)
assert.equal((await call('getRidePickupPin', driver.idToken, { bookingId })).status, 404)
const pinResult = await call('getRidePickupPin', passenger.idToken, { bookingId })
assert.match(pinResult.body.result.pin, /^\d{4}$/)
assert.equal((await call('getMyRideBooking', passenger.idToken,
  { role: 'passenger' })).body.result.booking.bookingId, bookingId)
assert.equal((await call('updateRideLocation', outsider.idToken,
  { lat: 26.145, lng: 91.735 })).status === 200, false)
assert.equal((await call('updateRideLocation', driver.idToken,
  { lat: 26.145, lng: 91.735 })).status, 200)
assert.equal((await call('getRideBooking', passenger.idToken,
  { bookingId })).body.result.driverLocation.lat, 26.145)
assert.equal((await call('actOnRideBooking', passenger.idToken, action('arrive'))).status, 403)
assert.equal((await call('actOnRideBooking', driver.idToken, action('arrive'))).body.result.status, 'arrived')
assert.notEqual((await call('actOnRideBooking', driver.idToken, action('noShow'))).status, 200)
const wrong = pinResult.body.result.pin === '0000' ? '0001' : '0000'
assert.notEqual((await call('actOnRideBooking', driver.idToken,
  action('verifyPin', { pin: wrong }))).status, 200)
assert.equal((await call('actOnRideBooking', driver.idToken,
  action('verifyPin', { pin: pinResult.body.result.pin }))).body.result.status, 'underway')
assert.notEqual((await call('actOnRideBooking', passenger.idToken,
  action('cancel', { reason: 'changeOfPlans' }))).status, 200)
const completion = action('complete')
assert.equal((await call('actOnRideBooking', driver.idToken, completion)).body.result.status, 'completed')
assert.equal((await call('actOnRideBooking', driver.idToken, completion)).body.result.receipt, true)
assert.equal((await db.doc(`passengerRideState/${passenger.localId}`).get()).get('bookingId'), undefined)
assert.equal((await db.doc(`dutyShifts/${first.shiftId}`).get()).get('activeBookingId'), undefined)
assert.equal((await call('getMyRideBooking', driver.idToken,
  { role: 'driver' })).body.result.booking.bookingId, bookingId)
assert.equal((await call('getRideBooking', passenger.idToken,
  { bookingId })).body.result.receiptStatus, 'outstanding')
assert.equal((await call('actOnRideBooking', driver.idToken,
  action('receivePayment', { paymentMethod: 'cash' }))).status, 200)
assert.equal((await call('getRideBooking', passenger.idToken,
  { bookingId })).body.result.receiptStatus, 'received')
const issueAction = { bookingId, actionId: randomUUID(), category: 'payment', note: 'Payment review requested' }
assert.equal((await call('createRideIssue', outsider.idToken, issueAction)).status, 404)
assert.equal((await call('createRideIssue', passenger.idToken, issueAction)).body.result.status, 'open')
assert.equal((await call('createRideIssue', passenger.idToken, issueAction)).status, 200)
assert.equal((await call('getMyRideIssue', passenger.idToken,
  { bookingId })).body.result.issue.category, 'payment')
assert.equal((await call('getMyRideIssue', outsider.idToken, { bookingId })).status, 404)

const second = await booked()
assert.equal((await call('actOnRideBooking', passenger.idToken,
  { bookingId: second.bookingId, operation: 'cancel', reason: 'safetyConcern',
    actionId: randomUUID() })).body.result.status, 'cancelled')
assert.equal((await db.doc(`dutyShifts/${second.shiftId}`).get()).get('activeBookingId'), undefined)

const third = await booked()
assert.equal((await call('actOnRideBooking', driver.idToken,
  { bookingId: third.bookingId, operation: 'arrive', actionId: randomUUID() })).status, 200)
await db.doc(`rideBookings/${third.bookingId}`).update({ arrivedAt: Timestamp.fromMillis(Date.now() - 6 * 60_000) })
assert.equal((await call('actOnRideBooking', driver.idToken,
  { bookingId: third.bookingId, operation: 'noShow', actionId: randomUUID() })).body.result.status, 'noShow')
assert.equal((await db.doc(`dutyShifts/${third.shiftId}`).get()).get('activeBookingId'), undefined)
console.log('M07 emulator smoke passed: access, PIN, location, arrival, wait, pickup, cancellation, completion, receipt, no-show, and issue reporting')
