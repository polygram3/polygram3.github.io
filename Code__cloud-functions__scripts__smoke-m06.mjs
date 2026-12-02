import assert from 'node:assert/strict'
import { randomInt, randomUUID } from 'node:crypto'
import { initializeApp } from 'firebase-admin/app'
import { getFirestore, Timestamp } from 'firebase-admin/firestore'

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
async function seedRide(passengerAccount, acceptedAt = Date.now()) {
  const requestId = `m06-${randomUUID()}`, shiftId = `m06-${randomUUID()}`
  await db.doc(`rideRequests/${requestId}`).set({ passengerId: passengerAccount.localId,
    driverId: driver.localId, shiftId, vehicleId: `vehicle-${requestId}`,
    passengerName: 'Synthetic Passenger', vehicleRegistration: 'AS 01 TEST 1',
    status: 'accepted', acceptedAt: Timestamp.fromMillis(acceptedAt) })
  await db.doc(`passengerRideState/${passengerAccount.localId}`).set({ requestId })
  await db.doc(`dutyShifts/${shiftId}`).set({ driverId: driver.localId,
    activeRequestId: requestId, status: 'busy' })
  await db.doc(`driverDutyState/${driver.localId}`).set({ shiftId })
  return { requestId, shiftId }
}

const first = await seedRide(passenger)
const { requestId } = first
let response = await call('getFareAgreement', outsider.idToken, { requestId })
assert.equal(response.status, 404)
response = await call('getFareAgreement', passenger.idToken, { requestId })
assert.equal(response.status, 200, JSON.stringify(response.body))
assert.equal(response.body.result.offerVersion, 0)
assert.notEqual((await call('submitFareOffer', passenger.idToken,
  { requestId, amountMinor: 18_000, expectedVersion: 0, actionId: randomUUID() })).status, 200)

const offerAction = randomUUID()
const firstOffer = { requestId, amountMinor: 18_000, expectedVersion: 0, actionId: offerAction }
response = await call('submitFareOffer', driver.idToken, firstOffer)
assert.equal(response.status, 200, JSON.stringify(response.body))
assert.equal(response.body.result.version, 1)
assert.equal((await call('submitFareOffer', driver.idToken, firstOffer)).body.result.version, 1)
assert.notEqual((await call('submitFareOffer', driver.idToken,
  { ...firstOffer, amountMinor: 19_000 })).status, 200)
response = await call('submitFareOffer', driver.idToken,
  { requestId, amountMinor: 21_000, expectedVersion: 1, actionId: randomUUID() })
assert.equal(response.body.result.version, 2)
const stale = await call('acceptFareOffer', passenger.idToken,
  { requestId, visibleVersion: 1, actionId: randomUUID() })
assert.notEqual(stale.status, 200)
assert.equal(stale.body.error.details.currentVersion, 2)
assert.equal((await db.doc(`rideBookings/${requestId}`).get()).exists, false)
assert.equal((await call('acceptFareOffer', outsider.idToken,
  { requestId, visibleVersion: 2, actionId: randomUUID() })).status, 404)
const acceptAction = randomUUID(), acceptance = { requestId, visibleVersion: 2, actionId: acceptAction }
response = await call('acceptFareOffer', passenger.idToken, acceptance)
assert.equal(response.status, 200, JSON.stringify(response.body))
assert.equal(response.body.result.bookingId, requestId)
assert.equal((await call('acceptFareOffer', passenger.idToken, acceptance)).body.result.bookingId, requestId)
assert.notEqual((await call('acceptFareOffer', passenger.idToken,
  { requestId, visibleVersion: 2, actionId: randomUUID() })).status, 200)
const booking = await db.doc(`rideBookings/${requestId}`).get()
assert.equal(booking.get('acceptedOfferVersion'), 2)
assert.equal(booking.get('agreedFareMinor'), 21_000)
assert.equal((await db.doc(`privateBookingSecrets/ride_${requestId}`).get()).exists, true)
assert.equal((await db.doc(`passengerRideState/${passenger.localId}`).get()).get('bookingId'), requestId)
assert.equal((await db.doc(`dutyShifts/${first.shiftId}`).get()).get('activeBookingId'), requestId)
assert.equal((await call('getMyM06Booking', passenger.idToken,
  { role: 'passenger' })).body.result.agreement.bookingId, requestId)
assert.equal((await call('getMyM06Booking', driver.idToken,
  { role: 'driver' })).body.result.agreement.bookingId, requestId)
assert.equal((await call('getMyM06Booking', outsider.idToken,
  { role: 'passenger' })).body.result.agreement, null)

const bargainingPassenger = await phone(), bargaining = await seedRide(bargainingPassenger)
assert.notEqual((await call('submitFareOffer', bargainingPassenger.idToken,
  { requestId: bargaining.requestId, amountMinor: 14_000, expectedVersion: 0,
    actionId: randomUUID() })).status, 200, 'driver must send the first fare')
assert.equal((await call('submitFareOffer', driver.idToken,
  { requestId: bargaining.requestId, amountMinor: 18_000, expectedVersion: 0,
    actionId: randomUUID() })).body.result.version, 1)
assert.equal((await call('submitFareOffer', bargainingPassenger.idToken,
  { requestId: bargaining.requestId, amountMinor: 15_000, expectedVersion: 1,
    actionId: randomUUID() })).body.result.version, 2)
assert.equal((await call('getFareAgreement', driver.idToken,
  { requestId: bargaining.requestId })).body.result.offerProposerId, bargainingPassenger.localId)
assert.notEqual((await call('acceptFareOffer', bargainingPassenger.idToken,
  { requestId: bargaining.requestId, visibleVersion: 2,
    actionId: randomUUID() })).status, 200, 'passenger cannot accept own counteroffer')
assert.notEqual((await call('acceptFareOffer', driver.idToken,
  { requestId: bargaining.requestId, visibleVersion: 1,
    actionId: randomUUID() })).status, 200, 'driver cannot accept stale fare')
assert.equal((await call('acceptFareOffer', driver.idToken,
  { requestId: bargaining.requestId, visibleVersion: 2,
    actionId: randomUUID() })).status, 200, 'driver accepts the passenger counteroffer')
assert.equal((await db.doc(`rideBookings/${bargaining.requestId}`).get()).get('agreedFareMinor'), 15_000)
assert.equal((await db.doc(`passengerRideState/${bargainingPassenger.localId}`).get())
  .get('bookingId'), bargaining.requestId)

const racer = await phone(), race = await seedRide(racer)
assert.equal((await call('submitFareOffer', driver.idToken,
  { requestId: race.requestId, amountMinor: 10_000, expectedVersion: 0,
    actionId: randomUUID() })).status, 200)
const [revised, accepted] = await Promise.all([
  call('submitFareOffer', driver.idToken, { requestId: race.requestId,
    amountMinor: 12_000, expectedVersion: 1, actionId: randomUUID() }),
  call('acceptFareOffer', racer.idToken, { requestId: race.requestId,
    visibleVersion: 1, actionId: randomUUID() }),
])
assert.notEqual(revised.status === 200, accepted.status === 200,
  'revision and acceptance cannot both commit')
const raceRide = await db.doc(`rideRequests/${race.requestId}`).get()
if (accepted.status === 200) assert.equal(raceRide.get('offerVersion'), 1)
else assert.equal(raceRide.get('offerVersion'), 2)

const latePassenger = await phone(), late = await seedRide(latePassenger, Date.now() - 6 * 60_000)
assert.equal((await call('getFareAgreement', latePassenger.idToken,
  { requestId: late.requestId })).body.result.status, 'expired')
assert.notEqual((await call('submitFareOffer', driver.idToken,
  { requestId: late.requestId, amountMinor: 10_000, expectedVersion: 0,
    actionId: randomUUID() })).status, 200)
assert.equal((await db.doc(`passengerRideState/${latePassenger.localId}`).get()).get('requestId'), undefined)

const callPassenger = await phone(), extended = await seedRide(callPassenger, Date.now() - 6 * 60_000)
const at = Timestamp.now(), sessionId = randomUUID()
await db.doc(`callSessions/ride_${extended.requestId}`).set({ status: 'active',
  providerVerifiedAt: at, lastConnectedAt: at, startedAt: at, sessionId,
  passengerTokenAt: at, driverTokenAt: at,
  participantUids: [callPassenger.localId, driver.localId] })
assert.equal((await call('getFareAgreement', callPassenger.idToken,
  { requestId: extended.requestId })).body.result.fareDeadline, null)
assert.equal((await call('submitFareOffer', driver.idToken,
  { requestId: extended.requestId, amountMinor: 15_000, expectedVersion: 0,
    actionId: randomUUID() })).status, 200)
assert.equal((await call('closeCallSession', outsider.idToken,
  { requestId: extended.requestId, sessionId })).status, 404)
assert.notEqual((await call('heartbeatCallSession', callPassenger.idToken,
  { requestId: extended.requestId, sessionId: randomUUID() })).status, 200)
assert.equal((await call('closeCallSession', driver.idToken,
  { requestId: extended.requestId, sessionId })).status, 200)
response = await call('getFareAgreement', callPassenger.idToken, { requestId: extended.requestId })
assert.ok(response.body.result.fareDeadline > Date.now())
assert.notEqual((await call('submitFareOffer', driver.idToken,
  { requestId: extended.requestId, amountMinor: 16_000, expectedVersion: 1,
    actionId: randomUUID() })).status, 200)
assert.equal((await call('acceptFareOffer', callPassenger.idToken,
  { requestId: extended.requestId, visibleVersion: 1, actionId: randomUUID() })).status, 200)
console.log('M06 emulator smoke passed: participant isolation, counteroffers, monotonic versions, stale rejection, idempotent booking, race, expiry, and call grace')
