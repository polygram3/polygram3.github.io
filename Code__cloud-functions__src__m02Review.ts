import { FieldValue, getFirestore, Timestamp } from 'firebase-admin/firestore'
import { getStorage } from 'firebase-admin/storage'
import { HttpsError, onCall } from 'firebase-functions/v2/https'
import { randomUUID } from 'node:crypto'

const region = 'asia-south1'

function driverIdOf(data: unknown): string {
  const id = (data as { driverId?: unknown })?.driverId
  if (typeof id !== 'string' || !/^[A-Za-z0-9_-]{1,128}$/.test(id)) {
    throw new HttpsError('invalid-argument', 'A valid driver ID is required.')
  }
  return id
}

function approvalInput(data: unknown, vehicle: boolean) {
  const body = data as Record<string, unknown>
  if (!body || typeof body !== 'object' || Array.isArray(body) ||
      Object.keys(body).some((key) => !['driverId', 'actionId', 'expectedRevision', 'capacity', 'note', 'vehicleId'].includes(key))) {
    throw new HttpsError('invalid-argument', 'Invalid review request.')
  }
  const driverId = driverIdOf(data)
  const actionId = body.actionId
  const expectedRevision = body.expectedRevision
  const note = typeof body.note === 'string' ? body.note.trim() : ''
  if (typeof actionId !== 'string' || !/^[A-Za-z0-9-]{16,64}$/.test(actionId) ||
      typeof expectedRevision !== 'number' || !Number.isInteger(expectedRevision) || expectedRevision < 1 ||
      note.length > 500 || (body.note !== undefined && typeof body.note !== 'string')) {
    throw new HttpsError('invalid-argument', 'Invalid review details.')
  }
  const capacity = body.capacity
  const vehicleId = body.vehicleId
  if (vehicleId !== undefined && (typeof vehicleId !== 'string' || !/^[a-f0-9]{32}$/.test(vehicleId))) {
    throw new HttpsError('invalid-argument', 'Invalid vehicle selection.')
  }
  if (vehicle ? (typeof capacity !== 'number' || !Number.isInteger(capacity) || capacity < 1 || capacity > 8)
    : capacity !== undefined) {
    throw new HttpsError('invalid-argument', 'Enter a valid passenger capacity.')
  }
  return { driverId, actionId, expectedRevision, note, vehicleId: vehicleId as string | undefined,
    capacity: vehicle ? capacity as number : null }
}

async function staffUid(auth: { uid: string; token: { firebase?: { sign_in_provider?: string } } } | undefined): Promise<string> {
  if (!auth) throw new HttpsError('unauthenticated', 'Sign in to continue.')
  if (auth.token.firebase?.sign_in_provider !== 'password') {
    throw new HttpsError('permission-denied', 'Staff sign-in is required.')
  }
  const db = getFirestore()
  const [account, staff] = await Promise.all([
    db.doc(`accounts/${auth.uid}`).get(), db.doc(`staffAccounts/${auth.uid}`).get(),
  ])
  if (account.get('accessStatus') !== 'active' || staff.get('enabled') !== true || staff.get('role') !== 'admin') {
    throw new HttpsError('permission-denied', 'Staff access is unavailable.')
  }
  return auth.uid
}

function privateBucket() {
  const name = process.env.EVIDENCE_STORAGE_BUCKET ||
    (process.env.FUNCTIONS_EMULATOR === 'true' ? `${process.env.GCLOUD_PROJECT}.firebasestorage.app` : undefined)
  return getStorage().bucket(name)
}

function latestEvidence(documents: FirebaseFirestore.QueryDocumentSnapshot[], driverId: string) {
  const latest = new Map<string, FirebaseFirestore.QueryDocumentSnapshot>()
  for (const doc of documents) {
    if (doc.get('ownerUid') !== driverId) continue
    const kind = `${doc.get('subjectId')}:${doc.get('kind')}`
    const uploadedAt = (doc.get('uploadedAt') as Timestamp | undefined)?.toMillis() ?? 0
    const previousAt = (latest.get(kind)?.get('uploadedAt') as Timestamp | undefined)?.toMillis() ?? 0
    if (!latest.has(kind) || uploadedAt > previousAt) latest.set(kind, doc)
  }
  return [...latest.values()]
}

export const getDriverReview = onCall({ region }, async (request) => {
  const actorUid = await staffUid(request.auth)
  const driverId = driverIdOf(request.data)
  const db = getFirestore()
  const [application, driver, passenger, evidence, relations] = await Promise.all([
    db.doc(`driverApplications/${driverId}`).get(), db.doc(`drivers/${driverId}`).get(),
    db.doc(`passengers/${driverId}`).get(),
    db.collection('evidence').where('ownerUid', '==', driverId).get(),
    db.collection('driverVehicles').where('driverId', '==', driverId).limit(50).get(),
  ])
  if (!application.exists || !driver.exists) throw new HttpsError('not-found', 'Driver application not found.')
  if (application.get('status') === 'draft') throw new HttpsError('failed-precondition', 'Draft is not under review.')
  const selectedRelation = relations.docs.find((doc) => doc.get('status') === 'pending') ?? relations.docs[0]
  const vehicleDocs = await Promise.all(relations.docs.map((item) => db.doc(`vehicles/${item.get('vehicleId')}`).get()))
  const vehicles = relations.docs.map((relation, index) => ({
    vehicleId: relation.get('vehicleId'), status: relation.get('status'),
    type: vehicleDocs[index]?.get('type') ?? null,
    registrationNumber: vehicleDocs[index]?.get('registrationNumber') ?? null,
    registeredOwner: vehicleDocs[index]?.get('ownerName') ?? null,
    claimedOwner: relation.get('claimedOwner') ?? application.get('vehicleDraft')?.ownerName ?? null,
    ownerAuthorizationRequired: !!relation.get('ownerAuthorizationEvidenceId'),
    capacity: relation.get('capacity') ?? null,
    rcExpiry: (relation.get('rcExpiry') as Timestamp | undefined)?.toDate().toISOString().slice(0, 10) ?? null,
    proposedRcExpiry: (relation.get('proposedRcExpiry') as Timestamp | undefined)?.toDate().toISOString().slice(0, 10) ?? null,
    evidenceSubjectId: relation.get('evidenceSubjectId') ?? driverId,
    reason: relation.get('reason') ?? null,
  }))
  const vehicle = vehicles.find((item) => item.vehicleId === selectedRelation?.get('vehicleId')) ?? null
  await db.collection('adminAudit').add({
    actorUid, action: 'getDriverReview', targetPath: application.ref.path,
    at: FieldValue.serverTimestamp(), reason: 'Manual driver and vehicle review',
    accessPurpose: 'driverOnboarding', schemaVersion: 1, updatedAt: FieldValue.serverTimestamp(),
  })
  return {
    driverId,
    displayName: passenger.get('displayName') ?? null,
    status: application.get('status'),
    revision: application.get('revision'),
    submittedAt: (application.get('submittedAt') as Timestamp | undefined)?.toDate().toISOString() ?? null,
    personStatus: driver.get('personStatus'),
    licenceExpiry: (driver.get('licenceExpiry') as Timestamp | undefined)?.toDate().toISOString().slice(0, 10) ?? null,
    proposedLicenceExpiry: application.get('proposedLicenceExpiry') ?? null,
    rejectionReason: application.get('rejectionReason') ?? null,
    vehicle,
    vehicles,
    evidence: latestEvidence(evidence.docs, driverId).map((doc) => ({
      evidenceId: doc.id,
      kind: doc.get('kind'),
      subjectId: doc.get('subjectId'),
      reviewStatus: doc.get('reviewStatus'),
      reviewerReason: doc.get('reviewerReason') ?? null,
      uploadedAt: (doc.get('uploadedAt') as Timestamp | undefined)?.toDate().toISOString() ?? null,
    })),
  }
})

export const getEvidencePreview = onCall({ region, memory: '512MiB' }, async (request) => {
  const actorUid = await staffUid(request.auth)
  const driverId = driverIdOf(request.data)
  const evidenceId = (request.data as { evidenceId?: unknown })?.evidenceId
  if (typeof evidenceId !== 'string' || !/^[A-Za-z0-9_-]{16,192}$/.test(evidenceId)) {
    throw new HttpsError('invalid-argument', 'A valid evidence ID is required.')
  }
  const db = getFirestore()
  const [evidence, application] = await Promise.all([
    db.doc(`evidence/${evidenceId}`).get(), db.doc(`driverApplications/${driverId}`).get(),
  ])
  if (application.get('status') === 'draft') throw new HttpsError('failed-precondition', 'Draft is not under review.')
  if (!evidence.exists || evidence.get('ownerUid') !== driverId) {
    throw new HttpsError('not-found', 'Evidence not found for this application.')
  }
  const storagePath = evidence.get('storagePath') as string
  if (typeof storagePath !== 'string' || !storagePath.startsWith(`private-evidence/${driverId}/`)) {
    throw new HttpsError('failed-precondition', 'Evidence path is invalid.')
  }
  await db.collection('adminAudit').add({
    actorUid, action: 'getEvidencePreview', targetPath: evidence.ref.path,
    at: FieldValue.serverTimestamp(), reason: 'Manual evidence inspection',
    accessPurpose: 'driverOnboarding', schemaVersion: 1, updatedAt: FieldValue.serverTimestamp(),
  })
  let metadata: { size?: string | number; contentType?: string;
    metadata?: Record<string, string | number | boolean | null> }
  let bytes: Buffer
  try {
    const file = privateBucket().file(storagePath)
    ;[metadata] = await file.getMetadata()
    if (!Number.isFinite(Number(metadata.size)) || Number(metadata.size) < 1 ||
        Number(metadata.size) > 4_000_000 || metadata.metadata?.firebaseStorageDownloadTokens ||
        !['image/jpeg', 'image/png', 'application/pdf'].includes(metadata.contentType ?? '')) {
      throw new HttpsError('failed-precondition', 'Evidence object is unavailable.')
    }
    ;[bytes] = await file.download()
  } catch (error) {
    if (error instanceof HttpsError) throw error
    const code = (error as { code?: unknown })?.code
    if (code === 404) throw new HttpsError('not-found', 'Stored evidence file is missing.')
    throw new HttpsError('unavailable', 'Private evidence storage is unavailable.')
  }
  return { contentType: metadata.contentType, base64: bytes.toString('base64') }
})

export const approveDriverPerson = onCall({ region }, async (request) => {
  const actorUid = await staffUid(request.auth)
  const { driverId, actionId, expectedRevision, note } = approvalInput(request.data, false)
  const db = getFirestore()
  const appRef = db.doc(`driverApplications/${driverId}`)
  const driverRef = db.doc(`drivers/${driverId}`)
  const accountRef = db.doc(`accounts/${driverId}`)
  const receiptRef = db.doc(`actionReceipts/${actorUid}_${actionId}`)
  const auditRef = db.doc(`adminAudit/${randomUUID()}`)
  const evidenceQuery = db.collection('evidence').where('ownerUid', '==', driverId)
  const relationQuery = db.collection('driverVehicles').where('driverId', '==', driverId).limit(50)
  return db.runTransaction(async (transaction) => {
    const [app, driver, account, receipt, evidence, relations] = await Promise.all([
      transaction.get(appRef), transaction.get(driverRef), transaction.get(accountRef), transaction.get(receiptRef),
      transaction.get(evidenceQuery), transaction.get(relationQuery),
    ])
    if (receipt.exists) {
      if (receipt.get('operation') !== 'approveDriverPerson') throw new HttpsError('already-exists', 'Action ID already used.')
      return { status: driver.get('personStatus'), revision: app.get('revision') }
    }
    if (app.get('status') !== 'pending' || driver.get('personStatus') !== 'pending') {
      throw new HttpsError('failed-precondition', 'Person review is not pending.')
    }
    if (app.get('revision') !== expectedRevision) {
      throw new HttpsError('aborted', 'Application changed. Refresh and try again.')
    }
    const expiry = driver.get('licenceExpiry') as Timestamp | undefined
    if (!expiry || expiry.toMillis() <= Date.now()) {
      throw new HttpsError('failed-precondition', 'Licence is expired.')
    }
    const latest = new Map(latestEvidence(evidence.docs, driverId).map((doc) =>
      [`${doc.get('subjectId')}:${doc.get('kind')}`, doc]))
    const required = ['profilePhoto', 'licenceFront', 'licenceBack', 'maskedAadhaar']
    if (required.some((kind) => !['pending', 'approved'].includes(latest.get(`${driverId}:${kind}`)?.get('reviewStatus')))) {
      throw new HttpsError('failed-precondition', 'Required person evidence is not pending.')
    }
    const vehicleApproved = relations.docs.some((doc) => doc.get('status') === 'approved')
    const now = FieldValue.serverTimestamp()
    if (!account.exists) throw new HttpsError('failed-precondition', 'Driver account is unavailable.')
    for (const kind of required) transaction.update(latest.get(`${driverId}:${kind}`)!.ref, { reviewStatus: 'approved', updatedAt: now })
    transaction.update(driverRef, { personStatus: 'approved', updatedAt: now })
    if (vehicleApproved) transaction.update(accountRef, { driverStatus: 'approved', updatedAt: now })
    transaction.update(appRef, {
      status: vehicleApproved ? 'approved' : 'pending',
      revision: expectedRevision + 1, updatedAt: now,
    })
    transaction.create(auditRef, {
      actorUid, action: 'approveDriverPerson', targetPath: driverRef.path,
      at: now, reason: note || 'Person evidence approved', accessPurpose: 'driverOnboarding',
      schemaVersion: 1, updatedAt: now,
    })
    transaction.create(receiptRef, {
      uid: actorUid, actionId, operation: 'approveDriverPerson', resultRef: driverRef.path,
      status: 'committed', schemaVersion: 1, createdAt: now, updatedAt: now,
    })
    return { status: 'approved', revision: expectedRevision + 1 }
  })
})

export const approveDriverVehicle = onCall({ region }, async (request) => {
  const actorUid = await staffUid(request.auth)
  const { driverId, actionId, expectedRevision, capacity, note, vehicleId } = approvalInput(request.data, true)
  const db = getFirestore()
  const appRef = db.doc(`driverApplications/${driverId}`)
  const driverRef = db.doc(`drivers/${driverId}`)
  const accountRef = db.doc(`accounts/${driverId}`)
  const receiptRef = db.doc(`actionReceipts/${actorUid}_${actionId}`)
  const auditRef = db.doc(`adminAudit/${randomUUID()}`)
  const evidenceQuery = db.collection('evidence').where('ownerUid', '==', driverId)
  const relationQuery = db.collection('driverVehicles').where('driverId', '==', driverId).limit(50)
  return db.runTransaction(async (transaction) => {
    const [app, driver, account, receipt, evidence, relations] = await Promise.all([
      transaction.get(appRef), transaction.get(driverRef), transaction.get(accountRef), transaction.get(receiptRef),
      transaction.get(evidenceQuery), transaction.get(relationQuery),
    ])
    if (receipt.exists) {
      if (receipt.get('operation') !== 'approveDriverVehicle') throw new HttpsError('already-exists', 'Action ID already used.')
      return { status: 'approved', revision: app.get('revision') }
    }
    const relation = relations.docs.find((doc) => doc.get('status') === 'pending' &&
      (!vehicleId || doc.get('vehicleId') === vehicleId))
    if (!['pending', 'approved'].includes(app.get('status')) || !relation) {
      throw new HttpsError('failed-precondition', 'Vehicle review is not pending.')
    }
    if (app.get('revision') !== expectedRevision) {
      throw new HttpsError('aborted', 'Application changed. Refresh and try again.')
    }
    const latest = new Map(latestEvidence(evidence.docs, driverId).map((doc) =>
      [`${doc.get('subjectId')}:${doc.get('kind')}`, doc]))
    const evidenceSubject = relation.get('evidenceSubjectId') ?? driverId
    const required = ['rc', ...(relation.get('ownerAuthorizationEvidenceId') ? ['ownerAuthorization'] : [])]
    if (required.some((kind) => !['pending', 'approved'].includes(latest.get(`${evidenceSubject}:${kind}`)?.get('reviewStatus')))) {
      throw new HttpsError('failed-precondition', 'Required vehicle evidence is not pending.')
    }
    const rcExpiry = relation.get('rcExpiry') as Timestamp | undefined
    if (!rcExpiry || rcExpiry.toMillis() <= Date.now()) throw new HttpsError('failed-precondition', 'RC is expired.')
    const now = FieldValue.serverTimestamp()
    if (!account.exists) throw new HttpsError('failed-precondition', 'Driver account is unavailable.')
    for (const kind of required) transaction.update(latest.get(`${evidenceSubject}:${kind}`)!.ref, { reviewStatus: 'approved', updatedAt: now })
    transaction.update(relation.ref, { status: 'approved', capacity, reviewedAt: now, updatedAt: now })
    if (driver.get('personStatus') === 'approved') {
      transaction.update(accountRef, { driverStatus: 'approved', updatedAt: now })
    }
    transaction.update(appRef, {
      status: driver.get('personStatus') === 'approved' ? 'approved' : 'pending',
      ...(app.get('pendingVehicleId') === relation.get('vehicleId') ? { vehicleDraftStatus: 'approved' } : {}),
      revision: expectedRevision + 1, updatedAt: now,
    })
    transaction.create(auditRef, {
      actorUid, action: 'approveDriverVehicle', targetPath: relation.ref.path,
      at: now, reason: note || 'Vehicle relation approved', accessPurpose: 'driverOnboarding',
      schemaVersion: 1, updatedAt: now,
    })
    transaction.create(receiptRef, {
      uid: actorUid, actionId, operation: 'approveDriverVehicle', resultRef: relation.ref.path,
      status: 'committed', schemaVersion: 1, createdAt: now, updatedAt: now,
    })
    return { status: 'approved', revision: expectedRevision + 1 }
  })
})
