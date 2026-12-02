import assert from 'node:assert/strict'
import { randomInt, randomUUID } from 'node:crypto'
import { initializeApp } from 'firebase-admin/app'
import { getFirestore } from 'firebase-admin/firestore'
import { getStorage } from 'firebase-admin/storage'

const project = 'demo-safarsaathi'
const authBase = `http://127.0.0.1:${process.env.M02_AUTH_PORT ?? '9099'}`
const functionBase = `http://127.0.0.1:${process.env.M02_FUNCTIONS_PORT ?? '5001'}/${project}/asia-south1`
const storageBase = `http://127.0.0.1:${process.env.M02_STORAGE_PORT ?? '9199'}/v0/b/${project}.firebasestorage.app/o`
process.env.FIRESTORE_EMULATOR_HOST ??= `127.0.0.1:${process.env.M02_FIRESTORE_PORT ?? '8080'}`
process.env.FIREBASE_STORAGE_EMULATOR_HOST ??= `127.0.0.1:${process.env.M02_STORAGE_PORT ?? '9199'}`
process.env.GCLOUD_PROJECT ??= project

async function post(url, body, token) {
  const response = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    body: JSON.stringify(body),
  })
  return { status: response.status, body: await response.json() }
}

async function phoneAccount() {
  const phoneNumber = `+1650555${randomInt(1000, 9999)}`
  const sent = await post(`${authBase}/identitytoolkit.googleapis.com/v1/accounts:sendVerificationCode?key=demo-key`,
    { phoneNumber, recaptchaToken: 'test' })
  assert.equal(sent.status, 200)
  const codes = await (await fetch(`${authBase}/emulator/v1/projects/${project}/verificationCodes`)).json()
  const sms = codes.verificationCodes.find((item) => item.sessionInfo === sent.body.sessionInfo)
  const signedIn = await post(`${authBase}/identitytoolkit.googleapis.com/v1/accounts:signInWithPhoneNumber?key=demo-key`,
    { sessionInfo: sent.body.sessionInfo, code: sms.code ?? sms.sessionCode })
  assert.equal(signedIn.status, 200)
  return signedIn.body
}

const call = (name, token, data = {}) => post(`${functionBase}/${name}`, { data }, token)
initializeApp({ projectId: project, storageBucket: `${project}.firebasestorage.app` })
const db = getFirestore()
const policyRef = db.doc('config/retentionPolicy')
const priorPolicy = await policyRef.get()
const applicant = await phoneAccount()
try {
  await call('getM01State', applicant.idToken)
  await call('savePassengerName', applicant.idToken, { actionId: randomUUID(), name: 'M02 Test Applicant' })
  const started = await call('startDriverApplication', applicant.idToken, { actionId: randomUUID() })
  assert.equal(started.status, 200, JSON.stringify(started.body))
  await policyRef.delete()
  assert.equal((await policyRef.get()).exists, false)
  const draft = await call('getM02Draft', applicant.idToken)
  assert.equal(draft.status, 200)
  assert.equal(draft.body.result.status, 'draft')
  const fakeImage = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/8o8AAAAASUVORK5CYII=', 'base64')
  const expiry = new Date(Date.now() + 365 * 86400000).toISOString().slice(0, 10)
  const identity = await call('saveDriverIdentity', applicant.idToken,
    { actionId: randomUUID(), expectedRevision: 1, licenceExpiry: expiry })
  assert.equal(identity.status, 200, JSON.stringify(identity.body))
  assert.equal(identity.body.result.revision, 2)
  const vehicle = await call('saveVehicleDraft', applicant.idToken,
    { actionId: randomUUID(), expectedRevision: 2, type: 'bike',
      registrationNumber: 'AS01AB1234', ownerName: 'Separate Owner', rcExpiry: expiry })
  assert.equal(vehicle.status, 200, JSON.stringify(vehicle.body))
  assert.equal(vehicle.body.result.revision, 3)
  const draftAccess = await call('getDriverAccess', applicant.idToken)
  assert.equal(draftAccess.body.result.destination, 'apply')

  const uploadId = randomUUID()
  const path = `private-evidence/${applicant.localId}/profilePhoto/${uploadId}`
  const other = await phoneAccount()
  const directUpload = await fetch(`${storageBase}?name=${encodeURIComponent(path)}`, {
    method: 'POST', headers: { Authorization: `Bearer ${applicant.idToken}`,
      'Content-Type': 'image/png', 'X-Goog-Upload-Protocol': 'raw' }, body: fakeImage,
  })
  assert.equal(directUpload.status, 403)
  const invalid = await call('uploadDriverEvidence', applicant.idToken,
    { actionId: randomUUID(), kind: 'profilePhoto', contentType: 'image/png', base64: Buffer.from('not-an-image').toString('base64') })
  assert.equal(invalid.status, 400)
  const wrongApplicant = await call('uploadDriverEvidence', other.idToken,
    { actionId: randomUUID(), kind: 'profilePhoto', contentType: 'image/png', base64: fakeImage.toString('base64') })
  assert.equal(wrongApplicant.status, 400)
  const uploaded = await call('uploadDriverEvidence', applicant.idToken,
    { actionId: uploadId, kind: 'profilePhoto', contentType: 'image/png', base64: fakeImage.toString('base64') })
  assert.equal(uploaded.status, 200, JSON.stringify(uploaded.body))
  const [storedMetadata] = await getStorage().bucket(`${project}.firebasestorage.app`).file(path).getMetadata()
  assert.ok(!storedMetadata.metadata?.firebaseStorageDownloadTokens)
  const retried = await call('uploadDriverEvidence', applicant.idToken,
    { actionId: uploadId, kind: 'profilePhoto', contentType: 'image/png', base64: fakeImage.toString('base64') })
  assert.equal(retried.status, 200)
  const uploadedDraft = await call('getM02Draft', applicant.idToken)
  assert.equal(uploadedDraft.body.result.revision, 4)
  assert.ok(uploadedDraft.body.result.evidence.some((item) => item.kind === 'profilePhoto'))
  assert.equal(uploadedDraft.body.result.vehicleDraft.registrationNumber, 'AS01AB1234')
  assert.equal(uploadedDraft.body.result.vehicleDraft.type, 'bike')
  const incomplete = await call('submitDriverApplication', applicant.idToken,
    { actionId: randomUUID(), expectedRevision: 4 })
  assert.equal(incomplete.status, 400)
  assert.equal(incomplete.body.error.details.reason, 'evidence_missing')
  for (const kind of ['licenceFront', 'licenceBack', 'maskedAadhaar', 'rc']) {
    const added = await call('uploadDriverEvidence', applicant.idToken,
      { actionId: randomUUID(), kind, contentType: 'image/png', base64: fakeImage.toString('base64') })
    assert.equal(added.status, 200, JSON.stringify(added.body))
  }
  const stale = await call('submitDriverApplication', applicant.idToken,
    { actionId: randomUUID(), expectedRevision: 4 })
  assert.equal(stale.status, 409)
  const missingAuthorization = await call('submitDriverApplication', applicant.idToken,
    { actionId: randomUUID(), expectedRevision: 8 })
  assert.equal(missingAuthorization.status, 400)
  assert.equal(missingAuthorization.body.error.details.reason, 'evidence_missing')
  const authorization = await call('uploadDriverEvidence', applicant.idToken,
    { actionId: randomUUID(), kind: 'ownerAuthorization', contentType: 'image/png', base64: fakeImage.toString('base64') })
  assert.equal(authorization.status, 200)
  const submitId = randomUUID()
  const submitted = await call('submitDriverApplication', applicant.idToken,
    { actionId: submitId, expectedRevision: 9 })
  assert.equal(submitted.status, 200, JSON.stringify(submitted.body))
  assert.equal(submitted.body.result.status, 'pending')
  const submittedAgain = await call('submitDriverApplication', applicant.idToken,
    { actionId: submitId, expectedRevision: 8 })
  assert.equal(submittedAgain.status, 200)
  const vehicleId = submitted.body.result.vehicleId
  assert.equal((await db.doc(`vehicles/${vehicleId}`).get()).get('type'), 'bike')
  const relationRef = db.doc(`driverVehicles/${applicant.localId}_${vehicleId}`)
  assert.equal((await relationRef.get()).get('status'), 'pending')
  assert.ok((await relationRef.get()).get('ownerAuthorizationEvidenceId'))
  const afterSubmit = await call('getM02Draft', applicant.idToken)
  assert.equal(afterSubmit.body.result.status, 'pending')
  assert.equal(afterSubmit.body.result.personStatus, 'pending')
  assert.equal(afterSubmit.body.result.vehicleStatus, 'pending')
  const pendingAccess = await call('getDriverAccess', applicant.idToken)
  assert.equal(pendingAccess.body.result.destination, 'status')
  assert.equal((await db.doc(`accounts/${applicant.localId}`).get()).get('driverStatus'), 'pending')
  const applicantReview = await call('getDriverReview', applicant.idToken, { driverId: applicant.localId })
  assert.equal(applicantReview.status, 403)
  const staffEmail = `m02-staff-${randomUUID()}@example.test`
  const staff = await post(`${authBase}/identitytoolkit.googleapis.com/v1/accounts:signUp?key=demo-key`,
    { email: staffEmail, password: 'local-emulator-only-password-12345', returnSecureToken: true })
  assert.equal(staff.status, 200)
  const unprovisioned = await call('getDriverReview', staff.body.idToken, { driverId: applicant.localId })
  assert.equal(unprovisioned.status, 403)
  await db.doc(`accounts/${staff.body.localId}`).set({ accessStatus: 'active', authProvider: 'password' })
  await db.doc(`staffAccounts/${staff.body.localId}`).set({ enabled: true, role: 'admin' })
  const review = await call('getDriverReview', staff.body.idToken, { driverId: applicant.localId })
  assert.equal(review.status, 200, JSON.stringify(review.body))
  assert.equal(review.body.result.vehicle.ownerAuthorizationRequired, true)
  const photoId = review.body.result.evidence.find((item) => item.kind === 'profilePhoto').evidenceId
  const preview = await call('getEvidencePreview', staff.body.idToken,
    { driverId: applicant.localId, evidenceId: photoId })
  assert.equal(preview.status, 200, JSON.stringify(preview.body))
  assert.equal(preview.body.result.contentType, 'image/png')
  const previewDenied = await call('getEvidencePreview', applicant.idToken,
    { driverId: applicant.localId, evidenceId: photoId })
  assert.equal(previewDenied.status, 403)
  const badCapacity = await call('approveDriverVehicle', staff.body.idToken,
    { driverId: applicant.localId, actionId: randomUUID(), expectedRevision: 10, capacity: 0 })
  assert.equal(badCapacity.status, 400)
  const vehicleApproval = await call('approveDriverVehicle', staff.body.idToken,
    { driverId: applicant.localId, actionId: randomUUID(), expectedRevision: 10, capacity: 3 })
  assert.equal(vehicleApproval.status, 200, JSON.stringify(vehicleApproval.body))
  assert.equal((await relationRef.get()).get('status'), 'approved')
  assert.equal((await db.doc(`driverApplications/${applicant.localId}`).get()).get('status'), 'pending')
  const personStillPendingAccess = await call('getDriverAccess', applicant.idToken)
  assert.equal(personStillPendingAccess.body.result.destination, 'status')
  const personApproval = await call('approveDriverPerson', staff.body.idToken,
    { driverId: applicant.localId, actionId: randomUUID(), expectedRevision: 11 })
  assert.equal(personApproval.status, 200, JSON.stringify(personApproval.body))
  assert.equal((await db.doc(`driverApplications/${applicant.localId}`).get()).get('status'), 'approved')
  assert.equal((await db.doc(`drivers/${applicant.localId}`).get()).get('personStatus'), 'approved')
  assert.equal((await relationRef.get()).get('capacity'), 3)
  assert.equal((await db.doc(`accounts/${applicant.localId}`).get()).get('driverStatus'), 'approved')
  const approvedAccess = await call('getDriverAccess', applicant.idToken)
  assert.equal(approvedAccess.status, 200, JSON.stringify(approvedAccess.body))
  assert.equal(approvedAccess.body.result.destination, 'dashboard')
  assert.equal(approvedAccess.body.result.status, 'approved')
  let rev = (await call('getM02Draft', applicant.idToken)).body.result.revision
  const add = await call('beginAdditionalVehicle', applicant.idToken,
    { actionId: randomUUID(), expectedRevision: rev })
  assert.equal(add.status, 200, JSON.stringify(add.body))
  rev = add.body.result.revision
  const draftId = add.body.result.vehicleDraftId
  const nextVehicle = await call('saveVehicleDraft', applicant.idToken,
    { actionId: randomUUID(), expectedRevision: rev, type: 'eRickshaw',
      registrationNumber: 'AS01CD5678', ownerName: 'M02 Test Applicant', rcExpiry: expiry })
  assert.equal(nextVehicle.status, 200, JSON.stringify(nextVehicle.body))
  rev = nextVehicle.body.result.revision
  const addRc = await call('uploadDriverEvidence', applicant.idToken,
    { actionId: randomUUID(), kind: 'rc', vehicleId: draftId,
      contentType: 'image/png', base64: fakeImage.toString('base64') })
  assert.equal(addRc.status, 200, JSON.stringify(addRc.body))
  rev++
  const addSubmit = await call('submitAdditionalVehicle', applicant.idToken,
    { actionId: randomUUID(), expectedRevision: rev })
  assert.equal(addSubmit.status, 200, JSON.stringify(addSubmit.body))
  rev = addSubmit.body.result.revision
  const secondVehicleId = addSubmit.body.result.vehicleId
  assert.equal((await call('getDriverAccess', applicant.idToken)).body.result.destination, 'dashboard')
  const addReview = await call('getDriverReview', staff.body.idToken, { driverId: applicant.localId })
  const addRcEvidence = addReview.body.result.evidence.find((item) => item.kind === 'rc' && item.subjectId === draftId)
  const correction = await call('requestDriverCorrection', staff.body.idToken,
    { driverId: applicant.localId, evidenceId: addRcEvidence.evidenceId,
      reason: 'Please replace the unreadable RC image', actionId: randomUUID(), expectedRevision: rev })
  assert.equal(correction.status, 200, JSON.stringify(correction.body))
  rev = correction.body.result.revision
  const replaceRc = await call('uploadDriverEvidence', applicant.idToken,
    { actionId: randomUUID(), kind: 'rc', vehicleId: draftId,
      contentType: 'image/png', base64: fakeImage.toString('base64') })
  assert.equal(replaceRc.status, 200, JSON.stringify(replaceRc.body))
  rev++
  const approveSecond = await call('approveDriverVehicle', staff.body.idToken,
    { driverId: applicant.localId, vehicleId: secondVehicleId,
      actionId: randomUUID(), expectedRevision: rev, capacity: 3 })
  assert.equal(approveSecond.status, 200, JSON.stringify(approveSecond.body))
  rev = approveSecond.body.result.revision
  assert.equal((await db.doc(`driverVehicles/${applicant.localId}_${secondVehicleId}`).get()).get('status'), 'approved')

  const laterExpiry = new Date(Date.now() + 730 * 86400000).toISOString().slice(0, 10)
  const renewalDate = await call('saveDriverIdentity', applicant.idToken,
    { actionId: randomUUID(), expectedRevision: rev, licenceExpiry: laterExpiry })
  assert.equal(renewalDate.status, 200, JSON.stringify(renewalDate.body))
  rev = renewalDate.body.result.revision
  for (const kind of ['licenceFront', 'licenceBack']) {
    const replaced = await call('uploadDriverEvidence', applicant.idToken,
      { actionId: randomUUID(), kind, contentType: 'image/png', base64: fakeImage.toString('base64') })
    assert.equal(replaced.status, 200, JSON.stringify(replaced.body))
    rev++
  }
  const oldExpiry = (await db.doc(`drivers/${applicant.localId}`).get()).get('licenceExpiry').toDate().toISOString().slice(0, 10)
  assert.equal(oldExpiry, expiry)
  const licenceRenewal = await call('approveDocumentRenewal', staff.body.idToken,
    { driverId: applicant.localId, scope: 'licence', actionId: randomUUID(), expectedRevision: rev })
  assert.equal(licenceRenewal.status, 200, JSON.stringify(licenceRenewal.body))
  rev = licenceRenewal.body.result.revision
  assert.equal((await db.doc(`drivers/${applicant.localId}`).get()).get('licenceExpiry').toDate().toISOString().slice(0, 10), laterExpiry)
  assert.equal((await call('getDriverAccess', applicant.idToken)).body.result.destination, 'dashboard')

  const rcRenewalUpload = await call('uploadDriverEvidence', applicant.idToken,
    { actionId: randomUUID(), kind: 'rc', vehicleId, contentType: 'image/png', base64: fakeImage.toString('base64') })
  assert.equal(rcRenewalUpload.status, 200, JSON.stringify(rcRenewalUpload.body))
  rev++
  const rcRenewalDate = await call('saveVehicleRenewalExpiry', applicant.idToken,
    { actionId: randomUUID(), expectedRevision: rev, vehicleId, rcExpiry: laterExpiry })
  assert.equal(rcRenewalDate.status, 200, JSON.stringify(rcRenewalDate.body))
  rev = rcRenewalDate.body.result.revision
  const rcRenewal = await call('approveDocumentRenewal', staff.body.idToken,
    { driverId: applicant.localId, scope: 'rc', vehicleId, actionId: randomUUID(), expectedRevision: rev })
  assert.equal(rcRenewal.status, 200, JSON.stringify(rcRenewal.body))
  rev = rcRenewal.body.result.revision
  assert.equal((await relationRef.get()).get('rcExpiry').toDate().toISOString().slice(0, 10), laterExpiry)

  const photoRenewal = await call('uploadDriverEvidence', applicant.idToken,
    { actionId: randomUUID(), kind: 'profilePhoto', contentType: 'image/png', base64: fakeImage.toString('base64') })
  assert.equal(photoRenewal.status, 200, JSON.stringify(photoRenewal.body))
  rev++
  const photoReview = await call('getDriverReview', staff.body.idToken, { driverId: applicant.localId })
  const photoRenewalId = photoReview.body.result.evidence.find((item) => item.kind === 'profilePhoto').evidenceId
  const photoCorrection = await call('requestDriverCorrection', staff.body.idToken,
    { driverId: applicant.localId, evidenceId: photoRenewalId, reason: 'Please upload a clearer profile photo',
      actionId: randomUUID(), expectedRevision: rev })
  assert.equal(photoCorrection.status, 200, JSON.stringify(photoCorrection.body))
  rev = photoCorrection.body.result.revision
  assert.equal((await call('getDriverAccess', applicant.idToken)).body.result.destination, 'dashboard')
  const correctedPhoto = await call('uploadDriverEvidence', applicant.idToken,
    { actionId: randomUUID(), kind: 'profilePhoto', contentType: 'image/png', base64: fakeImage.toString('base64') })
  assert.equal(correctedPhoto.status, 200, JSON.stringify(correctedPhoto.body))
  rev++
  const photoApproved = await call('approveDocumentRenewal', staff.body.idToken,
    { driverId: applicant.localId, scope: 'photo', actionId: randomUUID(), expectedRevision: rev })
  assert.equal(photoApproved.status, 200, JSON.stringify(photoApproved.body))
  rev = photoApproved.body.result.revision
  const thirdStart = await call('beginAdditionalVehicle', applicant.idToken,
    { actionId: randomUUID(), expectedRevision: rev })
  assert.equal(thirdStart.status, 200, JSON.stringify(thirdStart.body))
  rev = thirdStart.body.result.revision
  const thirdDraftId = thirdStart.body.result.vehicleDraftId
  const thirdSave = await call('saveVehicleDraft', applicant.idToken,
    { actionId: randomUUID(), expectedRevision: rev, type: 'car', registrationNumber: 'AS01GH3456',
      ownerName: 'M02 Test Applicant', rcExpiry: expiry })
  assert.equal(thirdSave.status, 200, JSON.stringify(thirdSave.body))
  rev = thirdSave.body.result.revision
  const thirdRc = await call('uploadDriverEvidence', applicant.idToken,
    { actionId: randomUUID(), kind: 'rc', vehicleId: thirdDraftId,
      contentType: 'image/png', base64: fakeImage.toString('base64') })
  assert.equal(thirdRc.status, 200, JSON.stringify(thirdRc.body))
  rev++
  const thirdSubmit = await call('submitAdditionalVehicle', applicant.idToken,
    { actionId: randomUUID(), expectedRevision: rev })
  assert.equal(thirdSubmit.status, 200, JSON.stringify(thirdSubmit.body))
  rev = thirdSubmit.body.result.revision
  const thirdReject = await call('rejectDriverReview', staff.body.idToken,
    { driverId: applicant.localId, scope: 'vehicle', vehicleId: thirdSubmit.body.result.vehicleId,
      reason: 'Vehicle RC details could not be verified', actionId: randomUUID(), expectedRevision: rev })
  assert.equal(thirdReject.status, 200, JSON.stringify(thirdReject.body))
  rev = thirdReject.body.result.revision
  assert.equal(thirdReject.body.result.status, 'approved')
  assert.equal((await call('getDriverAccess', applicant.idToken)).body.result.destination, 'dashboard')
  const expiredAt = new Date(Date.now() - 86400000)
  await relationRef.update({ rcExpiry: expiredAt })
  assert.equal((await call('getDriverAccess', applicant.idToken)).body.result.destination, 'dashboard')
  const secondRelationRef = db.doc(`driverVehicles/${applicant.localId}_${secondVehicleId}`)
  await secondRelationRef.update({ rcExpiry: expiredAt })
  assert.equal((await call('getDriverAccess', applicant.idToken)).body.result.destination, 'status')
  await secondRelationRef.update({ rcExpiry: new Date(`${expiry}T00:00:00Z`) })
  assert.equal((await call('getDriverAccess', applicant.idToken)).body.result.destination, 'dashboard')

  const rejectedApplicant = await phoneAccount()
  await call('getM01State', rejectedApplicant.idToken)
  await call('savePassengerName', rejectedApplicant.idToken,
    { actionId: randomUUID(), name: 'Rejected Applicant' })
  await call('startDriverApplication', rejectedApplicant.idToken, { actionId: randomUUID() })
  let rejectedRevision = 1
  const rejectedIdentity = await call('saveDriverIdentity', rejectedApplicant.idToken,
    { actionId: randomUUID(), expectedRevision: rejectedRevision, licenceExpiry: expiry })
  assert.equal(rejectedIdentity.status, 200)
  rejectedRevision++
  const rejectedVehicle = await call('saveVehicleDraft', rejectedApplicant.idToken,
    { actionId: randomUUID(), expectedRevision: rejectedRevision, type: 'car',
      registrationNumber: 'AS01EF9012', ownerName: 'Rejected Applicant', rcExpiry: expiry })
  assert.equal(rejectedVehicle.status, 200)
  rejectedRevision++
  for (const kind of ['profilePhoto', 'licenceFront', 'licenceBack', 'maskedAadhaar', 'rc']) {
    const added = await call('uploadDriverEvidence', rejectedApplicant.idToken,
      { actionId: randomUUID(), kind, contentType: 'image/png', base64: fakeImage.toString('base64') })
    assert.equal(added.status, 200, JSON.stringify(added.body))
    rejectedRevision++
  }
  const rejectedSubmit = await call('submitDriverApplication', rejectedApplicant.idToken,
    { actionId: randomUUID(), expectedRevision: rejectedRevision })
  assert.equal(rejectedSubmit.status, 200, JSON.stringify(rejectedSubmit.body))
  rejectedRevision = rejectedSubmit.body.result.revision
  const beforeCorrection = await call('getDriverReview', staff.body.idToken, { driverId: rejectedApplicant.localId })
  const frontId = beforeCorrection.body.result.evidence.find((item) => item.kind === 'licenceFront').evidenceId
  const flagged = await call('requestDriverCorrection', staff.body.idToken,
    { driverId: rejectedApplicant.localId, evidenceId: frontId,
      reason: 'The front image is too blurred to verify', actionId: randomUUID(), expectedRevision: rejectedRevision })
  assert.equal(flagged.status, 200, JSON.stringify(flagged.body))
  rejectedRevision = flagged.body.result.revision
  assert.equal((await call('getM02Draft', rejectedApplicant.idToken)).body.result.status, 'needsCorrection')
  const corrected = await call('uploadDriverEvidence', rejectedApplicant.idToken,
    { actionId: randomUUID(), kind: 'licenceFront', contentType: 'image/png', base64: fakeImage.toString('base64') })
  assert.equal(corrected.status, 200, JSON.stringify(corrected.body))
  rejectedRevision++
  assert.equal((await call('getM02Draft', rejectedApplicant.idToken)).body.result.status, 'pending')
  const approveCorrected = await call('approveDriverPerson', staff.body.idToken,
    { driverId: rejectedApplicant.localId, actionId: randomUUID(), expectedRevision: rejectedRevision })
  assert.equal(approveCorrected.status, 200, JSON.stringify(approveCorrected.body))
  rejectedRevision = approveCorrected.body.result.revision
  const rejectedDecision = await call('rejectDriverReview', staff.body.idToken,
    { driverId: rejectedApplicant.localId, scope: 'vehicle', reason: 'Vehicle RC cannot be verified',
      actionId: randomUUID(), expectedRevision: rejectedRevision })
  assert.equal(rejectedDecision.status, 200, JSON.stringify(rejectedDecision.body))
  rejectedRevision = rejectedDecision.body.result.revision
  assert.equal((await call('getDriverAccess', rejectedApplicant.idToken)).body.result.destination, 'status')
  assert.equal((await db.doc(`passengers/${rejectedApplicant.localId}`).get()).exists, true)
  const reopened = await call('reopenDriverApplication', staff.body.idToken,
    { driverId: rejectedApplicant.localId, reason: 'Applicant may submit a clearer RC',
      actionId: randomUUID(), expectedRevision: rejectedRevision })
  assert.equal(reopened.status, 200, JSON.stringify(reopened.body))
  rejectedRevision = reopened.body.result.revision
  const unchangedRetry = await call('submitDriverApplication', rejectedApplicant.idToken,
    { actionId: randomUUID(), expectedRevision: rejectedRevision })
  assert.equal(unchangedRetry.status, 400)
  assert.equal(unchangedRetry.body.error.details.reason, 'reopened_evidence_missing')
  const replacementAfterReopen = await call('uploadDriverEvidence', rejectedApplicant.idToken,
    { actionId: randomUUID(), kind: 'rc', contentType: 'image/png', base64: fakeImage.toString('base64') })
  assert.equal(replacementAfterReopen.status, 200, JSON.stringify(replacementAfterReopen.body))
  rejectedRevision++
  const resubmitted = await call('submitDriverApplication', rejectedApplicant.idToken,
    { actionId: randomUUID(), expectedRevision: rejectedRevision })
  assert.equal(resubmitted.status, 200, JSON.stringify(resubmitted.body))
  rejectedRevision = resubmitted.body.result.revision
  const approveReopened = await call('approveDriverVehicle', staff.body.idToken,
    { driverId: rejectedApplicant.localId, actionId: randomUUID(), expectedRevision: rejectedRevision, capacity: 2 })
  assert.equal(approveReopened.status, 200, JSON.stringify(approveReopened.body))
  assert.equal((await call('getDriverAccess', rejectedApplicant.idToken)).body.result.destination, 'dashboard')

  const personRejected = await phoneAccount()
  await call('getM01State', personRejected.idToken)
  await call('savePassengerName', personRejected.idToken,
    { actionId: randomUUID(), name: 'Person Recheck' })
  await call('startDriverApplication', personRejected.idToken, { actionId: randomUUID() })
  await call('saveDriverIdentity', personRejected.idToken,
    { actionId: randomUUID(), expectedRevision: 1, licenceExpiry: expiry })
  await call('saveVehicleDraft', personRejected.idToken,
    { actionId: randomUUID(), expectedRevision: 2, type: 'car',
      registrationNumber: 'AS01JK7890', ownerName: 'Person Recheck', rcExpiry: expiry })
  for (const kind of ['profilePhoto', 'licenceFront', 'licenceBack', 'maskedAadhaar', 'rc']) {
    const added = await call('uploadDriverEvidence', personRejected.idToken,
      { actionId: randomUUID(), kind, contentType: 'image/png', base64: fakeImage.toString('base64') })
    assert.equal(added.status, 200, JSON.stringify(added.body))
  }
  const personSubmit = await call('submitDriverApplication', personRejected.idToken,
    { actionId: randomUUID(), expectedRevision: 8 })
  assert.equal(personSubmit.status, 200, JSON.stringify(personSubmit.body))
  const personVehicleApproved = await call('approveDriverVehicle', staff.body.idToken,
    { driverId: personRejected.localId, actionId: randomUUID(), expectedRevision: 9, capacity: 3 })
  assert.equal(personVehicleApproved.status, 200, JSON.stringify(personVehicleApproved.body))
  const personReject = await call('rejectDriverReview', staff.body.idToken,
    { driverId: personRejected.localId, scope: 'person', reason: 'Licence image cannot be verified',
      actionId: randomUUID(), expectedRevision: 10 })
  assert.equal(personReject.status, 200, JSON.stringify(personReject.body))
  const personReopen = await call('reopenDriverApplication', staff.body.idToken,
    { driverId: personRejected.localId, reason: 'Submit a readable licence image',
      actionId: randomUUID(), expectedRevision: 11 })
  assert.equal(personReopen.status, 200, JSON.stringify(personReopen.body))
  const newFront = await call('uploadDriverEvidence', personRejected.idToken,
    { actionId: randomUUID(), kind: 'licenceFront', contentType: 'image/png', base64: fakeImage.toString('base64') })
  assert.equal(newFront.status, 200, JSON.stringify(newFront.body))
  const personResubmit = await call('submitDriverApplication', personRejected.idToken,
    { actionId: randomUUID(), expectedRevision: 13 })
  assert.equal(personResubmit.status, 200, JSON.stringify(personResubmit.body))
  const personReapproved = await call('approveDriverPerson', staff.body.idToken,
    { driverId: personRejected.localId, actionId: randomUUID(), expectedRevision: 14 })
  assert.equal(personReapproved.status, 200, JSON.stringify(personReapproved.body))
  assert.equal((await call('getDriverAccess', personRejected.idToken)).body.result.destination, 'dashboard')
  const restored = await call('getM01State', applicant.idToken)
  assert.equal(restored.body.result.driverStatus, 'approved')
  const audits = await db.collection('adminAudit').where('actorUid', '==', staff.body.localId).get()
  assert.ok(audits.size >= 4)
  const forbiddenRead = await fetch(`${storageBase}/${encodeURIComponent(path)}?alt=media`, {
    headers: { Authorization: `Bearer ${applicant.idToken}` },
  })
  assert.equal(forbiddenRead.status, 403)
  console.log('M02 emulator smoke passed: private evidence, corrections, rejection/reopen, renewals, multiple vehicles and scoped expiry')
} finally {
  if (priorPolicy.exists) await policyRef.set(priorPolicy.data())
  else await policyRef.delete()
}
