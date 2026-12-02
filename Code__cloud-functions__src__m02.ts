import { FieldValue, getFirestore, Timestamp } from 'firebase-admin/firestore'
import { getStorage } from 'firebase-admin/storage'
import { HttpsError, onCall } from 'firebase-functions/v2/https'
import { createHmac } from 'node:crypto'

const region = 'asia-south1'
const evidenceKinds = new Set([
  'profilePhoto', 'licenceFront', 'licenceBack', 'maskedAadhaar', 'rc', 'ownerAuthorization',
])
const imageTypes = new Set(['image/jpeg', 'image/png'])
const documentTypes = new Set([...imageTypes, 'application/pdf'])

function applicantUid(auth: { uid: string; token: { firebase?: { sign_in_provider?: string } } } | undefined): string {
  if (!auth) throw new HttpsError('unauthenticated', 'Sign in to continue.')
  if (auth.token.firebase?.sign_in_provider !== 'phone') {
    throw new HttpsError('permission-denied', 'A phone account is required.')
  }
  return auth.uid
}

function payload(data: unknown, keys: string[]): Record<string, unknown> {
  if (!data || typeof data !== 'object' || Array.isArray(data)) {
    throw new HttpsError('invalid-argument', 'Invalid request.')
  }
  const value = data as Record<string, unknown>
  if (Object.keys(value).some((key) => !keys.includes(key))) {
    throw new HttpsError('invalid-argument', 'Unexpected input.')
  }
  return value
}

function actionId(value: unknown): string {
  if (typeof value !== 'string' || !/^[a-zA-Z0-9-]{16,64}$/.test(value)) {
    throw new HttpsError('invalid-argument', 'A valid action ID is required.')
  }
  return value
}

function revision(value: unknown): number {
  if (typeof value !== 'number' || !Number.isInteger(value) || value < 1) {
    throw new HttpsError('invalid-argument', 'A valid revision is required.')
  }
  return value
}

function evidenceBucket() {
  const name = process.env.EVIDENCE_STORAGE_BUCKET ||
    (process.env.FUNCTIONS_EMULATOR === 'true' ? `${process.env.GCLOUD_PROJECT}.firebasestorage.app` : undefined)
  return getStorage().bucket(name)
}

function evidenceMime(kind: string, contentType: string): boolean {
  return (kind === 'profilePhoto' ? imageTypes : documentTypes).has(contentType)
}

export const getM02Draft = onCall({ region }, async (request) => {
  const uid = applicantUid(request.auth)
  const db = getFirestore()
  const [account, driver, application, evidence, relations] = await Promise.all([
    db.doc(`accounts/${uid}`).get(), db.doc(`drivers/${uid}`).get(),
    db.doc(`driverApplications/${uid}`).get(),
    db.collection('evidence').where('ownerUid', '==', uid).get(),
    db.collection('driverVehicles').where('driverId', '==', uid).limit(50).get(),
  ])
  if (!['active', 'restricted'].includes(account.get('accessStatus'))) {
    throw new HttpsError('permission-denied', 'Account access is unavailable.')
  }
  const latest = new Map<string, { evidenceId: string; kind: string; subjectId: string;
    reviewStatus: string; reviewerReason: string | null; uploadedAt: number }>()
  for (const document of evidence.docs) {
    if (document.get('subjectId') !== uid &&
        !relations.docs.some((relation) => relation.get('vehicleId') === document.get('subjectId') ||
          relation.get('evidenceSubjectId') === document.get('subjectId')) &&
        document.get('subjectId') !== application.get('vehicleDraftId')) continue
    const kind = document.get('kind') as string
    const subjectId = document.get('subjectId') as string
    const mapKey = `${subjectId}:${kind}`
    const uploadedAt = (document.get('uploadedAt') as Timestamp | undefined)?.toMillis() ?? 0
    if (!latest.has(mapKey) || uploadedAt > latest.get(mapKey)!.uploadedAt) {
      latest.set(mapKey, { evidenceId: document.id, kind, subjectId,
        reviewStatus: document.get('reviewStatus'), reviewerReason: document.get('reviewerReason') ?? null, uploadedAt })
    }
  }
  const expiry = driver.get('licenceExpiry') as Timestamp | undefined
  const reopenedAt = application.get('reopenedAt') as Timestamp | undefined
  const reopenEvidenceReady = application.get('status') !== 'reopened' ||
    (!!reopenedAt && evidence.docs.some((item) => item.get('subjectId') === uid &&
      ((item.get('uploadedAt') as Timestamp | undefined)?.toMillis() ?? 0) > reopenedAt.toMillis()))
  const selectedRelation = relations.docs.find((item) => item.get('status') === 'pending') ??
    relations.docs.find((item) => item.get('status') === 'approved') ?? relations.docs[0]
  const vehicles = relations.empty ? [] : await db.getAll(
    ...relations.docs.map((item) => db.doc(`vehicles/${item.get('vehicleId')}`)))
  return {
    status: application.exists ? application.get('status') : null,
    personStatus: driver.get('personStatus') ?? null,
    vehicleStatus: selectedRelation?.get('status') ?? null,
    submittedAt: (application.get('submittedAt') as Timestamp | undefined)?.toDate().toISOString() ?? null,
    revision: application.exists ? application.get('revision') : null,
    licenceExpiry: expiry ? expiry.toDate().toISOString().slice(0, 10) : null,
    proposedLicenceExpiry: application.get('proposedLicenceExpiry') ?? null,
    rejectionReason: application.get('rejectionReason') ?? null,
    reopenEvidenceReady,
    vehicleDraftId: application.get('vehicleDraftId') ?? null,
    vehicleDraftStatus: application.get('vehicleDraftStatus') ?? null,
    pendingVehicleId: application.get('pendingVehicleId') ?? null,
    vehicleDraft: application.get('vehicleDraft') ?? null,
    vehicles: relations.docs.map((relation, index) => ({ vehicleId: relation.get('vehicleId'),
      registrationNumber: vehicles[index]?.get('registrationNumber') ?? null,
      type: vehicles[index]?.get('type') ?? null,
      status: relation.get('status'), capacity: relation.get('capacity') ?? null,
      rcExpiry: (relation.get('rcExpiry') as Timestamp | undefined)?.toDate().toISOString().slice(0, 10) ?? null,
      reason: relation.get('reason') ?? null })),
    evidence: [...latest.values()].map(({ uploadedAt, ...item }) => item),
  }
})

export const uploadDriverEvidence = onCall({ region, memory: '512MiB' }, async (request) => {
  const uid = applicantUid(request.auth)
  const data = payload(request.data, ['actionId', 'kind', 'contentType', 'base64', 'vehicleId'])
  const id = actionId(data.actionId)
  const kind = data.kind
  const contentType = data.contentType
  const encoded = data.base64
  if (typeof kind !== 'string' || !evidenceKinds.has(kind) ||
      typeof contentType !== 'string' || !evidenceMime(kind, contentType)) {
    throw new HttpsError('invalid-argument', 'Unsupported document type.')
  }
  if (typeof encoded !== 'string' || encoded.length > 5_400_000 ||
      !/^[A-Za-z0-9+/]*={0,2}$/.test(encoded)) {
    throw new HttpsError('invalid-argument', 'Document is too large or invalid.')
  }
  const bytes = Buffer.from(encoded, 'base64')
  if (bytes.length < 1 || bytes.length > 4_000_000 || bytes.toString('base64') !== encoded) {
    throw new HttpsError('invalid-argument', 'Document is too large or invalid.')
  }
  const validSignature = contentType === 'image/png'
    ? bytes.subarray(0, 8).equals(Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]))
    : contentType === 'image/jpeg'
      ? bytes.subarray(0, 3).equals(Buffer.from([255, 216, 255]))
      : bytes.subarray(0, 5).toString() === '%PDF-'
  if (!validSignature) throw new HttpsError('invalid-argument', 'Document content does not match its format.')
  const db = getFirestore()
  const accountRef = db.doc(`accounts/${uid}`)
  const applicationRef = db.doc(`driverApplications/${uid}`)
  const evidenceRef = db.doc(`evidence/${uid}_${id}`)
  const receiptRef = db.doc(`actionReceipts/${uid}_${id}`)
  const [account, application, evidence, receipt] = await Promise.all([
    accountRef.get(), applicationRef.get(), evidenceRef.get(), receiptRef.get(),
  ])
  if (receipt.exists || evidence.exists) {
    if (receipt.get('operation') !== 'uploadDriverEvidence' || evidence.get('kind') !== kind) {
      throw new HttpsError('already-exists', 'Action ID was used for another document.')
    }
    return { kind, status: 'pending' }
  }
  if (account.get('accessStatus') !== 'active' ||
      !['draft', 'reopened', 'needsCorrection', 'approved'].includes(application.get('status'))) {
    throw new HttpsError('failed-precondition', 'Application is not accepting evidence.')
  }
  const currentEvidence = await db.collection('evidence').where('ownerUid', '==', uid).get()
  const requestedVehicle = data.vehicleId
  if (requestedVehicle !== undefined && (typeof requestedVehicle !== 'string' || !/^[a-f0-9]{32}$/.test(requestedVehicle))) {
    throw new HttpsError('invalid-argument', 'Invalid vehicle ID.')
  }
  const subjectId = typeof requestedVehicle === 'string' ? requestedVehicle : uid
  if (requestedVehicle !== undefined && kind !== 'rc' && kind !== 'ownerAuthorization') {
    throw new HttpsError('invalid-argument', 'Vehicle scope is not valid for this document.')
  }
  const latest = currentEvidence.docs.filter((doc) => doc.get('kind') === kind &&
    doc.get('subjectId') === subjectId).sort((a, b) =>
    ((b.get('uploadedAt') as Timestamp | undefined)?.toMillis() ?? 0) -
    ((a.get('uploadedAt') as Timestamp | undefined)?.toMillis() ?? 0))[0]
  const latestByScope = new Map<string, FirebaseFirestore.QueryDocumentSnapshot>()
  for (const item of currentEvidence.docs) {
    const scopedKind = `${item.get('subjectId')}:${item.get('kind')}`
    const previous = latestByScope.get(scopedKind)
    if (!previous || ((item.get('uploadedAt') as Timestamp | undefined)?.toMillis() ?? 0) >
        ((previous.get('uploadedAt') as Timestamp | undefined)?.toMillis() ?? 0)) latestByScope.set(scopedKind, item)
  }
  const remainingCorrections = [...latestByScope.entries()].some(([scope, item]) =>
    scope !== `${subjectId}:${kind}` && item.get('reviewStatus') === 'needsCorrection')
  if (application.get('status') === 'needsCorrection' && latest?.get('reviewStatus') !== 'needsCorrection') {
    throw new HttpsError('failed-precondition', 'Only the flagged document may be replaced.')
  }
  if (application.get('status') === 'approved' && requestedVehicle === application.get('vehicleDraftId') &&
      application.get('vehicleDraftStatus') === 'pending' && latest?.get('reviewStatus') !== 'needsCorrection') {
    throw new HttpsError('failed-precondition', 'Vehicle review is pending. Wait for a correction request.')
  }
  if (application.get('status') === 'approved' &&
      !['profilePhoto', 'licenceFront', 'licenceBack', 'rc', 'ownerAuthorization'].includes(kind)) {
    throw new HttpsError('failed-precondition', 'This document cannot be renewed.')
  }
  let superseded = latest
  if (requestedVehicle && application.get('status') === 'approved' &&
      !(application.get('vehicleDraftId') === requestedVehicle &&
        ['draft', 'pending'].includes(application.get('vehicleDraftStatus')))) {
    const relation = await db.doc(`driverVehicles/${uid}_${requestedVehicle}`).get()
    if (!relation.exists || relation.get('status') !== 'approved') {
      throw new HttpsError('failed-precondition', 'Approved vehicle is required for renewal.')
    }
    if (!latest) {
      const oldSubject = relation.get('evidenceSubjectId') ?? uid
      superseded = currentEvidence.docs.filter((doc) => doc.get('kind') === kind &&
        doc.get('subjectId') === oldSubject).sort((a, b) =>
        ((b.get('uploadedAt') as Timestamp | undefined)?.toMillis() ?? 0) -
        ((a.get('uploadedAt') as Timestamp | undefined)?.toMillis() ?? 0))[0]
    }
  }
  const storagePath = `private-evidence/${uid}/${kind}/${id}`
  const file = evidenceBucket().file(storagePath)
  await file.save(bytes, {
    resumable: false,
    metadata: { contentType },
    preconditionOpts: { ifGenerationMatch: 0 },
  })
  const [metadata] = await file.getMetadata()
  if (metadata.metadata?.firebaseStorageDownloadTokens) {
    await file.delete()
    throw new HttpsError('internal', 'Private document could not be secured.')
  }
  return db.runTransaction(async (transaction) => {
    const driverRef = db.doc(`drivers/${uid}`)
    const relationQuery = db.collection('driverVehicles').where('driverId', '==', uid).limit(50)
    const [currentAccount, currentApplication, currentEvidence, currentReceipt, driver, relations] = await Promise.all([
      transaction.get(accountRef), transaction.get(applicationRef),
      transaction.get(evidenceRef), transaction.get(receiptRef), transaction.get(driverRef), transaction.get(relationQuery),
    ])
    if (currentReceipt.exists || currentEvidence.exists) {
      if (currentReceipt.get('operation') !== 'uploadDriverEvidence' || currentEvidence.get('kind') !== kind) {
        throw new HttpsError('already-exists', 'Action ID was used for another document.')
      }
      return { kind, status: 'pending' }
    }
    if (currentAccount.get('accessStatus') !== 'active' ||
        !['draft', 'reopened', 'needsCorrection', 'approved'].includes(currentApplication.get('status')) ||
        currentApplication.get('revision') !== application.get('revision')) {
      throw new HttpsError('failed-precondition', 'Application is no longer accepting evidence.')
    }
    const now = FieldValue.serverTimestamp()
    transaction.create(evidenceRef, {
      ownerUid: uid, subjectType: requestedVehicle ? 'vehicle' : 'driverApplication', subjectId,
      kind, storagePath, reviewStatus: 'pending', revision: 1, schemaVersion: 1,
      ...(superseded ? { supersedesId: superseded.id } : {}),
      uploadedAt: now, createdAt: now, updatedAt: now,
    })
    const corrected = currentApplication.get('status') === 'needsCorrection' && !remainingCorrections
    transaction.update(applicationRef, { revision: (currentApplication.get('revision') as number) + 1,
      ...(corrected ? { status: 'pending' } : {}), updatedAt: now })
    if (corrected) {
      for (const relation of relations.docs) if (relation.get('status') === 'needsCorrection') {
        transaction.update(relation.ref, { status: 'pending', updatedAt: now })
      }
      if (driver.get('personStatus') === 'needsCorrection') transaction.update(driverRef, { personStatus: 'pending', updatedAt: now })
    }
    transaction.create(receiptRef, {
      uid, actionId: id, operation: 'uploadDriverEvidence', resultRef: evidenceRef.path,
      status: 'committed', schemaVersion: 1, createdAt: now, updatedAt: now,
    })
    return { kind, status: 'pending' }
  })
})

export const saveDriverIdentity = onCall({ region }, async (request) => {
  const uid = applicantUid(request.auth)
  const data = payload(request.data, ['actionId', 'expectedRevision', 'licenceExpiry'])
  const id = actionId(data.actionId)
  const expected = revision(data.expectedRevision)
  const value = data.licenceExpiry
  if (typeof value !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(value)) {
    throw new HttpsError('invalid-argument', 'Enter a valid licence expiry date.')
  }
  const date = new Date(`${value}T00:00:00.000Z`)
  if (Number.isNaN(date.getTime()) || date.toISOString().slice(0, 10) !== value ||
      date.getTime() <= Date.now() || date.getTime() > Date.now() + 20 * 365.25 * 86400000) {
    throw new HttpsError('invalid-argument', 'Enter a future licence expiry date.')
  }
  const db = getFirestore()
  const accountRef = db.doc(`accounts/${uid}`)
  const appRef = db.doc(`driverApplications/${uid}`)
  const driverRef = db.doc(`drivers/${uid}`)
  const receiptRef = db.doc(`actionReceipts/${uid}_${id}`)
  return db.runTransaction(async (transaction) => {
    const [account, app, driver, receipt] = await Promise.all([
      transaction.get(accountRef), transaction.get(appRef), transaction.get(driverRef), transaction.get(receiptRef),
    ])
    if (receipt.exists) {
      if (receipt.get('operation') !== 'saveDriverIdentity') {
        throw new HttpsError('already-exists', 'Action ID was used for another operation.')
      }
      return { revision: app.get('revision') }
    }
    if (account.get('accessStatus') !== 'active' ||
        !['draft', 'reopened', 'needsCorrection', 'approved'].includes(app.get('status')) || !driver.exists) {
      throw new HttpsError('failed-precondition', 'A current driver application is required.')
    }
    if (app.get('revision') !== expected) throw new HttpsError('aborted', 'Application changed. Refresh and try again.')
    const now = FieldValue.serverTimestamp()
    if (app.get('status') === 'approved') {
      transaction.update(appRef, { proposedLicenceExpiry: value, revision: expected + 1, updatedAt: now })
    } else {
      transaction.update(driverRef, { licenceExpiry: Timestamp.fromDate(date), updatedAt: now })
      transaction.update(appRef, { revision: expected + 1, updatedAt: now })
    }
    transaction.create(receiptRef, {
      uid, actionId: id, operation: 'saveDriverIdentity', resultRef: driverRef.path,
      status: 'committed', schemaVersion: 1, createdAt: now, updatedAt: now,
    })
    return { revision: expected + 1 }
  })
})

export const saveVehicleDraft = onCall({ region }, async (request) => {
  const uid = applicantUid(request.auth)
  const data = payload(request.data, ['actionId', 'expectedRevision', 'type', 'brand', 'registrationNumber', 'ownerName', 'rcExpiry'])
  const id = actionId(data.actionId)
  const expected = revision(data.expectedRevision)
  const type = data.type
  const registrationNumber = typeof data.registrationNumber === 'string'
    ? data.registrationNumber.toUpperCase().replace(/[^A-Z0-9]/g, '') : ''
  const ownerName = typeof data.ownerName === 'string'
    ? data.ownerName.trim().replace(/\s+/g, ' ') : ''
  const brand = typeof data.brand === 'string' ? data.brand.trim().replace(/\s+/g, ' ') : ''
  const rcExpiry = data.rcExpiry
  if (type !== 'bike' && type !== 'car' && type !== 'eRickshaw') {
    throw new HttpsError('invalid-argument', 'Choose a vehicle type.')
  }
  if (!/^[A-Z0-9]{6,12}$/.test(registrationNumber)) {
    throw new HttpsError('invalid-argument', 'Enter a valid vehicle registration.')
  }
  if (ownerName.length < 2 || ownerName.length > 80) {
    throw new HttpsError('invalid-argument', 'Enter the registered owner name.')
  }
  if (brand.length > 40 || /[\p{C}]/u.test(brand)) {
    throw new HttpsError('invalid-argument', 'Enter a valid vehicle brand.')
  }
  if (typeof rcExpiry !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(rcExpiry) ||
      Number.isNaN(Date.parse(`${rcExpiry}T00:00:00Z`)) ||
      new Date(`${rcExpiry}T00:00:00Z`).toISOString().slice(0, 10) !== rcExpiry ||
      Date.parse(`${rcExpiry}T00:00:00Z`) <= Date.now()) {
    throw new HttpsError('invalid-argument', 'Enter a future RC expiry date.')
  }
  const db = getFirestore()
  const accountRef = db.doc(`accounts/${uid}`)
  const appRef = db.doc(`driverApplications/${uid}`)
  const receiptRef = db.doc(`actionReceipts/${uid}_${id}`)
  return db.runTransaction(async (transaction) => {
    const [account, app, receipt] = await Promise.all([
      transaction.get(accountRef), transaction.get(appRef), transaction.get(receiptRef),
    ])
    if (receipt.exists) {
      if (receipt.get('operation') !== 'saveVehicleDraft') {
        throw new HttpsError('already-exists', 'Action ID was used for another operation.')
      }
      return { revision: app.get('revision') }
    }
    if (account.get('accessStatus') !== 'active' ||
        !(['draft', 'reopened', 'needsCorrection'].includes(app.get('status')) ||
          (app.get('status') === 'approved' && app.get('vehicleDraftStatus') === 'draft'))) {
      throw new HttpsError('failed-precondition', 'A current vehicle draft is required.')
    }
    if (app.get('revision') !== expected) throw new HttpsError('aborted', 'Application changed. Refresh and try again.')
    const now = FieldValue.serverTimestamp()
    transaction.update(appRef, {
      vehicleDraft: { type, brand, registrationNumber, ownerName, rcExpiry },
      revision: expected + 1, updatedAt: now,
    })
    transaction.create(receiptRef, {
      uid, actionId: id, operation: 'saveVehicleDraft', resultRef: appRef.path,
      status: 'committed', schemaVersion: 1, createdAt: now, updatedAt: now,
    })
    return { revision: expected + 1 }
  })
})

export const submitDriverApplication = onCall({ region, secrets: ['VEHICLE_REGISTRATION_HMAC_KEY'] }, async (request) => {
  const uid = applicantUid(request.auth)
  const data = payload(request.data, ['actionId', 'expectedRevision'])
  const id = actionId(data.actionId)
  const expected = revision(data.expectedRevision)
  // The demo project contains synthetic data. Keep its IDs stable even when the
  // local emulator was started without a configured Secret Manager value.
  const key = process.env.VEHICLE_REGISTRATION_HMAC_KEY ||
    (process.env.FUNCTIONS_EMULATOR === 'true' ? 'local-only-synthetic-registration-key' : undefined)
  if (!key || key.length < 24) {
    throw new HttpsError('failed-precondition', 'Vehicle registration protection is not configured.',
      { reason: 'registration_protection_unconfigured' })
  }
  const db = getFirestore()
  const accountRef = db.doc(`accounts/${uid}`)
  const passengerRef = db.doc(`passengers/${uid}`)
  const driverRef = db.doc(`drivers/${uid}`)
  const appRef = db.doc(`driverApplications/${uid}`)
  const receiptRef = db.doc(`actionReceipts/${uid}_${id}`)
  const evidenceQuery = db.collection('evidence').where('ownerUid', '==', uid)
  return db.runTransaction(async (transaction) => {
    const [account, passenger, driver, app, receipt, evidence] = await Promise.all([
      transaction.get(accountRef), transaction.get(passengerRef), transaction.get(driverRef),
      transaction.get(appRef), transaction.get(receiptRef), transaction.get(evidenceQuery),
    ])
    if (receipt.exists) {
      if (receipt.get('operation') !== 'submitDriverApplication') {
        throw new HttpsError('already-exists', 'Action ID was used for another operation.')
      }
      return { status: app.get('status'), revision: app.get('revision') }
    }
    if (account.get('accessStatus') !== 'active' || !passenger.exists ||
        !['draft', 'reopened', 'needsCorrection'].includes(app.get('status')) ||
        !['applicant', 'pending', 'needsCorrection', 'approved'].includes(driver.get('personStatus'))) {
      throw new HttpsError('failed-precondition', 'A current driver draft is required.',
        { reason: 'draft_unavailable' })
    }
    if (app.get('revision') !== expected) {
      throw new HttpsError('aborted', 'Application changed. Refresh and try again.')
    }
    if (app.get('status') === 'reopened') {
      const reopenedAt = app.get('reopenedAt') as Timestamp | undefined
      if (!reopenedAt || !evidence.docs.some((document) =>
        document.get('subjectId') === uid &&
        ((document.get('uploadedAt') as Timestamp | undefined)?.toMillis() ?? 0) > reopenedAt.toMillis())) {
        throw new HttpsError('failed-precondition', 'Replace the rejected evidence before resubmitting.',
          { reason: 'reopened_evidence_missing' })
      }
    }
    const expiry = driver.get('licenceExpiry') as Timestamp | undefined
    if (!expiry || expiry.toMillis() <= Date.now()) {
      throw new HttpsError('failed-precondition', 'A future licence expiry is required.',
        { reason: 'licence_expired' })
    }
    const vehicleDraft = app.get('vehicleDraft') as { type?: unknown; brand?: unknown; registrationNumber?: unknown; ownerName?: unknown; rcExpiry?: unknown } | undefined
    const type = vehicleDraft?.type
    const brand = vehicleDraft?.brand
    const registrationNumber = vehicleDraft?.registrationNumber
    const ownerName = vehicleDraft?.ownerName
    const rcExpiry = vehicleDraft?.rcExpiry
    if ((type !== 'bike' && type !== 'car' && type !== 'eRickshaw') ||
        typeof registrationNumber !== 'string' || !/^[A-Z0-9]{6,12}$/.test(registrationNumber) ||
        typeof ownerName !== 'string' || ownerName.length < 2 || ownerName.length > 80 ||
        typeof rcExpiry !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(rcExpiry) ||
        Date.parse(`${rcExpiry}T00:00:00Z`) <= Date.now()) {
      throw new HttpsError('failed-precondition', 'Complete vehicle details before submitting.',
        { reason: 'vehicle_incomplete' })
    }
    const latest = new Map<string, FirebaseFirestore.QueryDocumentSnapshot>()
    for (const document of evidence.docs) {
      if (document.get('subjectId') !== uid || document.get('subjectType') !== 'driverApplication') continue
      const kind = document.get('kind') as string
      const current = latest.get(kind)
      const uploadedAt = (document.get('uploadedAt') as Timestamp | undefined)?.toMillis() ?? 0
      const currentAt = (current?.get('uploadedAt') as Timestamp | undefined)?.toMillis() ?? 0
      if (!current || uploadedAt > currentAt) latest.set(kind, document)
    }
    const ownerMismatch = ownerName.trim().toLocaleLowerCase() !==
      String(passenger.get('displayName')).trim().toLocaleLowerCase()
    const required = ['profilePhoto', 'licenceFront', 'licenceBack', 'maskedAadhaar', 'rc',
      ...(ownerMismatch ? ['ownerAuthorization'] : [])]
    if (required.some((kind) => !['pending', 'approved'].includes(latest.get(kind)?.get('reviewStatus')))) {
      throw new HttpsError('failed-precondition', 'Upload all required documents before submitting.',
        { reason: 'evidence_missing' })
    }
    const registrationKey = createHmac('sha256', key).update(registrationNumber).digest('hex')
    const vehicleId = registrationKey.slice(0, 32)
    const vehicleRef = db.doc(`vehicles/${vehicleId}`)
    const relationRef = db.doc(`driverVehicles/${uid}_${vehicleId}`)
    const [vehicle, relation] = await Promise.all([
      transaction.get(vehicleRef), transaction.get(relationRef),
    ])
    if (vehicle.exists && vehicle.get('registrationNumber') !== registrationNumber) {
      throw new HttpsError('failed-precondition', 'Vehicle registration needs support review.',
        { reason: 'registration_review' })
    }
    const retainingApprovedVehicle = relation.exists && relation.get('status') === 'approved' &&
      app.get('status') === 'reopened' && driver.get('personStatus') === 'applicant'
    if (relation.exists && !['rejected', 'needsCorrection'].includes(relation.get('status')) &&
        !retainingApprovedVehicle) {
      throw new HttpsError('failed-precondition', 'This vehicle relation already exists.',
        { reason: 'relation_exists' })
    }
    const now = FieldValue.serverTimestamp()
    if (!vehicle.exists) {
      transaction.create(vehicleRef, {
        vehicleId, registrationKey, registrationNumber, type, ownerName,
        ...(typeof brand === 'string' && brand ? { brand } : {}),
        schemaVersion: 1, createdAt: now, updatedAt: now,
      })
    } else if (typeof brand === 'string' && brand && !vehicle.get('brand')) {
      transaction.update(vehicleRef, { brand, updatedAt: now })
    }
    const relationData = {
      driverId: uid, vehicleId, status: 'pending',
      claimedOwner: ownerName,
      rcExpiry: Timestamp.fromDate(new Date(`${rcExpiry}T00:00:00Z`)),
      ...(ownerMismatch ? { ownerAuthorizationEvidenceId: latest.get('ownerAuthorization')!.id } : {}),
      updatedAt: now,
    }
    if (!relation.exists) transaction.create(relationRef, { ...relationData, schemaVersion: 1, createdAt: now })
    else if (!retainingApprovedVehicle) transaction.update(relationRef, relationData)
    if (driver.get('personStatus') !== 'approved') transaction.update(driverRef, { personStatus: 'pending', updatedAt: now })
    transaction.update(accountRef, { driverStatus: 'pending', updatedAt: now })
    transaction.update(appRef, { status: 'pending', revision: expected + 1,
      submittedAt: now, updatedAt: now })
    for (const kind of ['licenceFront', 'licenceBack']) {
      transaction.update(latest.get(kind)!.ref, { expiresAt: expiry, updatedAt: now })
    }
    transaction.update(latest.get('rc')!.ref, { expiresAt: Timestamp.fromDate(new Date(`${rcExpiry}T00:00:00Z`)), updatedAt: now })
    transaction.create(receiptRef, {
      uid, actionId: id, operation: 'submitDriverApplication', resultRef: appRef.path,
      status: 'committed', schemaVersion: 1, createdAt: now, updatedAt: now,
    })
    return { status: 'pending', revision: expected + 1, vehicleId }
  })
})
