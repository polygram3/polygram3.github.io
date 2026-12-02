import { FieldValue, getFirestore, Timestamp } from 'firebase-admin/firestore'
import { HttpsError, onCall } from 'firebase-functions/v2/https'
import { createHmac, randomBytes } from 'node:crypto'

const region = 'asia-south1'
const kinds = new Set(['profilePhoto', 'licenceFront', 'licenceBack', 'maskedAadhaar', 'rc', 'ownerAuthorization'])

function input(data: unknown, allowed: string[]) {
  if (!data || typeof data !== 'object' || Array.isArray(data) ||
      Object.keys(data).some((key) => !allowed.includes(key))) {
    throw new HttpsError('invalid-argument', 'Invalid review request.')
  }
  const body = data as Record<string, unknown>
  if (typeof body.actionId !== 'string' || !/^[A-Za-z0-9-]{16,64}$/.test(body.actionId) ||
      typeof body.expectedRevision !== 'number' || !Number.isInteger(body.expectedRevision) || body.expectedRevision < 1) {
    throw new HttpsError('invalid-argument', 'Action ID and revision are required.')
  }
  return body
}

function driverId(body: Record<string, unknown>): string {
  if (typeof body.driverId !== 'string' || !/^[A-Za-z0-9_-]{1,128}$/.test(body.driverId)) {
    throw new HttpsError('invalid-argument', 'Invalid driver ID.')
  }
  return body.driverId
}

async function staff(auth: { uid: string; token: { firebase?: { sign_in_provider?: string } } } | undefined) {
  if (!auth) throw new HttpsError('unauthenticated', 'Sign in to continue.')
  if (auth.token.firebase?.sign_in_provider !== 'password') throw new HttpsError('permission-denied', 'Staff sign-in is required.')
  const db = getFirestore()
  const [account, member] = await Promise.all([
    db.doc(`accounts/${auth.uid}`).get(), db.doc(`staffAccounts/${auth.uid}`).get(),
  ])
  if (account.get('accessStatus') !== 'active' || member.get('enabled') !== true || member.get('role') !== 'admin') {
    throw new HttpsError('permission-denied', 'Staff access is unavailable.')
  }
  return auth.uid
}

function note(body: Record<string, unknown>) {
  const value = typeof body.reason === 'string' ? body.reason.trim() : ''
  if (value.length < 8 || value.length > 500) throw new HttpsError('invalid-argument', 'Enter a reason of 8–500 characters.')
  return value
}

function receipt(tx: FirebaseFirestore.Transaction, ref: FirebaseFirestore.DocumentReference,
  uid: string, id: string, operation: string, resultRef: string, now: FieldValue) {
  tx.create(ref, { uid, actionId: id, operation, resultRef, status: 'committed',
    schemaVersion: 1, createdAt: now, updatedAt: now })
}

function audit(tx: FirebaseFirestore.Transaction, actorUid: string, action: string, targetPath: string,
  reason: string, now: FieldValue) {
  tx.create(getFirestore().collection('adminAudit').doc(), { actorUid, action, targetPath, reason,
    accessPurpose: 'driverOnboarding', at: now, schemaVersion: 1, updatedAt: now })
}

export const requestDriverCorrection = onCall({ region }, async (request) => {
  const actorUid = await staff(request.auth)
  const body = input(request.data, ['driverId', 'evidenceId', 'reason', 'actionId', 'expectedRevision'])
  const uid = driverId(body)
  const reason = note(body)
  if (typeof body.evidenceId !== 'string' || !/^[A-Za-z0-9_-]{16,192}$/.test(body.evidenceId)) {
    throw new HttpsError('invalid-argument', 'Select a document.')
  }
  const db = getFirestore()
  const appRef = db.doc(`driverApplications/${uid}`)
  const evidenceRef = db.doc(`evidence/${body.evidenceId}`)
  const driverRef = db.doc(`drivers/${uid}`)
  const accountRef = db.doc(`accounts/${uid}`)
  const receiptRef = db.doc(`actionReceipts/${actorUid}_${body.actionId}`)
  const relationQuery = db.collection('driverVehicles').where('driverId', '==', uid).limit(50)
  return db.runTransaction(async (tx) => {
    const [app, evidence, driver, account, saved, relations] = await Promise.all([
      tx.get(appRef), tx.get(evidenceRef), tx.get(driverRef), tx.get(accountRef), tx.get(receiptRef), tx.get(relationQuery),
    ])
    if (saved.exists) {
      if (saved.get('operation') !== 'requestDriverCorrection' || saved.get('resultRef') !== evidenceRef.path) {
        throw new HttpsError('already-exists', 'Action ID already used.')
      }
      return { status: app.get('status'), revision: app.get('revision') }
    }
    if (app.get('revision') !== body.expectedRevision) throw new HttpsError('aborted', 'Application changed. Refresh and try again.')
    if (!['pending', 'approved', 'needsCorrection'].includes(app.get('status')) ||
        evidence.get('ownerUid') !== uid || !kinds.has(evidence.get('kind'))) {
      throw new HttpsError('failed-precondition', 'Document is not reviewable.')
    }
    const kind = evidence.get('kind') as string
    const person = !['rc', 'ownerAuthorization'].includes(kind)
    const targetRelation = relations.docs.find((relation) => relation.get('vehicleId') === evidence.get('subjectId') ||
      relation.get('evidenceSubjectId') === evidence.get('subjectId')) ??
      (evidence.get('subjectId') === uid ? relations.docs.find((relation) => !relation.get('evidenceSubjectId')) : undefined)
    if (!person && !targetRelation) throw new HttpsError('failed-precondition', 'Vehicle review is unavailable.')
    const all = await tx.get(db.collection('evidence').where('ownerUid', '==', uid))
    const newer = all.docs.some((doc) => doc.id !== evidence.id && doc.get('kind') === kind &&
      doc.get('subjectId') === evidence.get('subjectId') &&
      ((doc.get('uploadedAt') as Timestamp | undefined)?.toMillis() ?? 0) >
      ((evidence.get('uploadedAt') as Timestamp | undefined)?.toMillis() ?? 0))
    if (newer || evidence.get('reviewStatus') === 'needsCorrection') {
      throw new HttpsError('failed-precondition', 'Select the current document.')
    }
    const now = FieldValue.serverTimestamp()
    tx.update(evidenceRef, { reviewStatus: 'needsCorrection', reviewerReason: reason, updatedAt: now })
    // An early renewal or photo correction does not revoke the currently approved record.
    if (app.get('status') !== 'approved') {
      if (person && driver.get('personStatus') !== 'approved') tx.update(driverRef, { personStatus: 'needsCorrection', updatedAt: now })
      if (!person && targetRelation!.get('status') !== 'approved') {
        tx.update(targetRelation!.ref, { status: 'needsCorrection', updatedAt: now })
      }
      tx.update(appRef, { status: 'needsCorrection', revision: (body.expectedRevision as number) + 1, updatedAt: now })
      if (account.exists && account.get('driverStatus') !== 'approved') tx.update(accountRef, { driverStatus: 'needsCorrection', updatedAt: now })
    } else tx.update(appRef, { revision: (body.expectedRevision as number) + 1, updatedAt: now })
    audit(tx, actorUid, 'requestDriverCorrection', evidenceRef.path, reason, now)
    receipt(tx, receiptRef, actorUid, body.actionId as string, 'requestDriverCorrection', evidenceRef.path, now)
    return { status: app.get('status') === 'approved' ? 'approved' : 'needsCorrection',
      revision: (body.expectedRevision as number) + 1 }
  })
})

export const rejectDriverReview = onCall({ region }, async (request) => {
  const actorUid = await staff(request.auth)
  const body = input(request.data, ['driverId', 'scope', 'vehicleId', 'reason', 'actionId', 'expectedRevision'])
  const uid = driverId(body)
  const reason = note(body)
  if (body.scope !== 'person' && body.scope !== 'vehicle') throw new HttpsError('invalid-argument', 'Select a review scope.')
  const db = getFirestore()
  const appRef = db.doc(`driverApplications/${uid}`)
  const driverRef = db.doc(`drivers/${uid}`)
  const accountRef = db.doc(`accounts/${uid}`)
  const receiptRef = db.doc(`actionReceipts/${actorUid}_${body.actionId}`)
  const relations = db.collection('driverVehicles').where('driverId', '==', uid).limit(50)
  return db.runTransaction(async (tx) => {
    const [app, driver, account, saved, vehicles] = await Promise.all([
      tx.get(appRef), tx.get(driverRef), tx.get(accountRef), tx.get(receiptRef), tx.get(relations),
    ])
    if (saved.exists) {
      if (saved.get('operation') !== 'rejectDriverReview') throw new HttpsError('already-exists', 'Action ID already used.')
      return { status: app.get('status'), revision: app.get('revision') }
    }
    if (app.get('revision') !== body.expectedRevision) throw new HttpsError('aborted', 'Application changed. Refresh and try again.')
    const relation = vehicles.docs.find((item) => item.get('vehicleId') === body.vehicleId) ??
      vehicles.docs.find((item) => item.get('status') === 'pending' || item.get('status') === 'needsCorrection')
    if (body.scope === 'vehicle' && !relation) throw new HttpsError('failed-precondition', 'Vehicle review is unavailable.')
    if (body.scope === 'person' && !['pending', 'needsCorrection'].includes(driver.get('personStatus'))) {
      throw new HttpsError('failed-precondition', 'Person review is unavailable.')
    }
    if (body.scope === 'vehicle' && !['pending', 'needsCorrection'].includes(relation!.get('status'))) {
      throw new HttpsError('failed-precondition', 'Vehicle review is unavailable.')
    }
    const now = FieldValue.serverTimestamp()
    if (body.scope === 'person') tx.update(driverRef, { personStatus: 'rejected', updatedAt: now })
    else tx.update(relation!.ref, { status: 'rejected', reason, reviewedAt: now, updatedAt: now })
    const otherApproved = vehicles.docs.some((item) => item.id !== relation?.id && item.get('status') === 'approved')
    const keepApproved = body.scope === 'vehicle' && driver.get('personStatus') === 'approved' && otherApproved
    tx.update(appRef, { status: keepApproved ? 'approved' : 'rejected', rejectionReason: reason,
      ...(relation && app.get('pendingVehicleId') === relation.get('vehicleId') ? { vehicleDraftStatus: 'rejected' } : {}),
      revision: (body.expectedRevision as number) + 1, updatedAt: now })
    if (account.exists) tx.update(accountRef, { driverStatus: keepApproved ? 'approved' : 'rejected', updatedAt: now })
    const target = body.scope === 'person' ? driverRef.path : relation!.ref.path
    audit(tx, actorUid, 'rejectDriverReview', target, reason, now)
    receipt(tx, receiptRef, actorUid, body.actionId as string, 'rejectDriverReview', target, now)
    return { status: keepApproved ? 'approved' : 'rejected', revision: (body.expectedRevision as number) + 1 }
  })
})

export const reopenDriverApplication = onCall({ region }, async (request) => {
  const actorUid = await staff(request.auth)
  const body = input(request.data, ['driverId', 'reason', 'actionId', 'expectedRevision'])
  const uid = driverId(body)
  const reason = note(body)
  const db = getFirestore()
  const appRef = db.doc(`driverApplications/${uid}`)
  const driverRef = db.doc(`drivers/${uid}`)
  const accountRef = db.doc(`accounts/${uid}`)
  const receiptRef = db.doc(`actionReceipts/${actorUid}_${body.actionId}`)
  return db.runTransaction(async (tx) => {
    const [app, driver, account, saved] = await Promise.all([
      tx.get(appRef), tx.get(driverRef), tx.get(accountRef), tx.get(receiptRef),
    ])
    if (saved.exists) {
      if (saved.get('operation') !== 'reopenDriverApplication') throw new HttpsError('already-exists', 'Action ID already used.')
      return { status: app.get('status'), revision: app.get('revision') }
    }
    if (app.get('status') !== 'rejected' || !driver.exists || !account.exists) {
      throw new HttpsError('failed-precondition', 'Only a rejected application may be reopened.')
    }
    if (app.get('revision') !== body.expectedRevision) throw new HttpsError('aborted', 'Application changed. Refresh and try again.')
    const now = FieldValue.serverTimestamp()
    tx.update(appRef, { status: 'reopened', reopenedAt: now, reopenReason: reason,
      revision: (body.expectedRevision as number) + 1, updatedAt: now })
    if (driver.get('personStatus') === 'rejected') tx.update(driverRef, { personStatus: 'applicant', updatedAt: now })
    tx.update(accountRef, { driverStatus: 'reopened', updatedAt: now })
    audit(tx, actorUid, 'reopenDriverApplication', appRef.path, reason, now)
    receipt(tx, receiptRef, actorUid, body.actionId as string, 'reopenDriverApplication', appRef.path, now)
    return { status: 'reopened', revision: (body.expectedRevision as number) + 1 }
  })
})

function phoneUid(auth: { uid: string; token: { firebase?: { sign_in_provider?: string } } } | undefined) {
  if (!auth) throw new HttpsError('unauthenticated', 'Sign in to continue.')
  if (auth.token.firebase?.sign_in_provider !== 'phone') throw new HttpsError('permission-denied', 'A phone account is required.')
  return auth.uid
}

export const beginAdditionalVehicle = onCall({ region }, async (request) => {
  const uid = phoneUid(request.auth)
  const body = input(request.data, ['actionId', 'expectedRevision'])
  const db = getFirestore()
  const appRef = db.doc(`driverApplications/${uid}`)
  const driverRef = db.doc(`drivers/${uid}`)
  const accountRef = db.doc(`accounts/${uid}`)
  const receiptRef = db.doc(`actionReceipts/${uid}_${body.actionId}`)
  return db.runTransaction(async (tx) => {
    const [app, driver, account, saved] = await Promise.all([
      tx.get(appRef), tx.get(driverRef), tx.get(accountRef), tx.get(receiptRef),
    ])
    if (saved.exists) {
      if (saved.get('operation') !== 'beginAdditionalVehicle') throw new HttpsError('already-exists', 'Action ID already used.')
      return { revision: app.get('revision'), vehicleDraftId: app.get('vehicleDraftId') }
    }
    if (account.get('accessStatus') !== 'active' || app.get('status') !== 'approved' ||
        driver.get('personStatus') !== 'approved' || app.get('vehicleDraftStatus') === 'pending' ||
        app.get('vehicleDraftStatus') === 'draft') {
      throw new HttpsError('failed-precondition', 'A completed driver review is required.')
    }
    if (app.get('revision') !== body.expectedRevision) throw new HttpsError('aborted', 'Application changed. Refresh and try again.')
    const vehicleDraftId = randomBytes(16).toString('hex')
    const now = FieldValue.serverTimestamp()
    tx.update(appRef, { vehicleDraft: FieldValue.delete(), vehicleDraftId, vehicleDraftStatus: 'draft',
      revision: (body.expectedRevision as number) + 1, updatedAt: now })
    receipt(tx, receiptRef, uid, body.actionId as string, 'beginAdditionalVehicle', appRef.path, now)
    return { revision: (body.expectedRevision as number) + 1, vehicleDraftId }
  })
})

export const submitAdditionalVehicle = onCall({ region, secrets: ['VEHICLE_REGISTRATION_HMAC_KEY'] }, async (request) => {
  const uid = phoneUid(request.auth)
  const body = input(request.data, ['actionId', 'expectedRevision'])
  const key = process.env.VEHICLE_REGISTRATION_HMAC_KEY ||
    (process.env.FUNCTIONS_EMULATOR === 'true' ? 'local-only-synthetic-registration-key' : undefined)
  if (!key || key.length < 24) throw new HttpsError('failed-precondition', 'Vehicle registration protection is not configured.')
  const db = getFirestore()
  const appRef = db.doc(`driverApplications/${uid}`)
  const accountRef = db.doc(`accounts/${uid}`)
  const passengerRef = db.doc(`passengers/${uid}`)
  const receiptRef = db.doc(`actionReceipts/${uid}_${body.actionId}`)
  const evidenceQuery = db.collection('evidence').where('ownerUid', '==', uid)
  return db.runTransaction(async (tx) => {
    const [app, account, passenger, saved, evidence] = await Promise.all([
      tx.get(appRef), tx.get(accountRef), tx.get(passengerRef), tx.get(receiptRef), tx.get(evidenceQuery),
    ])
    if (saved.exists) {
      if (saved.get('operation') !== 'submitAdditionalVehicle') throw new HttpsError('already-exists', 'Action ID already used.')
      return { revision: app.get('revision'), vehicleId: app.get('pendingVehicleId') }
    }
    if (account.get('accessStatus') !== 'active' || app.get('status') !== 'approved' ||
        app.get('vehicleDraftStatus') !== 'draft' || !passenger.exists) {
      throw new HttpsError('failed-precondition', 'An additional vehicle draft is required.')
    }
    if (app.get('revision') !== body.expectedRevision) throw new HttpsError('aborted', 'Application changed. Refresh and try again.')
    const draftId = app.get('vehicleDraftId') as string
    const draft = app.get('vehicleDraft') as { type?: string; registrationNumber?: string; ownerName?: string; rcExpiry?: string } | undefined
    if (!draft || !['bike', 'car', 'eRickshaw'].includes(draft.type ?? '') ||
        !/^[A-Z0-9]{6,12}$/.test(draft.registrationNumber ?? '') || !draft.ownerName ||
        !/^[0-9]{4}-[0-9]{2}-[0-9]{2}$/.test(draft.rcExpiry ?? '') ||
        Date.parse(`${draft.rcExpiry}T00:00:00Z`) <= Date.now()) {
      throw new HttpsError('failed-precondition', 'Complete vehicle details and future RC expiry.')
    }
    const latest = new Map<string, FirebaseFirestore.QueryDocumentSnapshot>()
    for (const item of evidence.docs) {
      if (item.get('subjectId') !== draftId) continue
      const kind = item.get('kind') as string
      const prior = latest.get(kind)
      if (!prior || ((item.get('uploadedAt') as Timestamp | undefined)?.toMillis() ?? 0) >
          ((prior.get('uploadedAt') as Timestamp | undefined)?.toMillis() ?? 0)) latest.set(kind, item)
    }
    const ownerMismatch = draft.ownerName.trim().toLowerCase() !== String(passenger.get('displayName')).trim().toLowerCase()
    if (latest.get('rc')?.get('reviewStatus') !== 'pending' ||
        (ownerMismatch && latest.get('ownerAuthorization')?.get('reviewStatus') !== 'pending')) {
      throw new HttpsError('failed-precondition', 'Upload the vehicle documents.')
    }
    const registrationKey = createHmac('sha256', key).update(draft.registrationNumber!).digest('hex')
    const vehicleId = registrationKey.slice(0, 32)
    const vehicleRef = db.doc(`vehicles/${vehicleId}`)
    const relationRef = db.doc(`driverVehicles/${uid}_${vehicleId}`)
    const [vehicle, relation] = await Promise.all([tx.get(vehicleRef), tx.get(relationRef)])
    if (relation.exists && relation.get('status') !== 'rejected') {
      throw new HttpsError('failed-precondition', 'This vehicle is already linked to the driver.')
    }
    if (vehicle.exists && (vehicle.get('registrationNumber') !== draft.registrationNumber ||
        vehicle.get('type') !== draft.type)) {
      throw new HttpsError('failed-precondition', 'Registration details need support review.')
    }
    const now = FieldValue.serverTimestamp()
    if (!vehicle.exists) tx.create(vehicleRef, { vehicleId, registrationKey,
      registrationNumber: draft.registrationNumber, type: draft.type, ownerName: draft.ownerName,
      schemaVersion: 1, createdAt: now, updatedAt: now })
    const details = { driverId: uid, vehicleId, status: 'pending', evidenceSubjectId: draftId,
      claimedOwner: draft.ownerName,
      rcExpiry: Timestamp.fromDate(new Date(`${draft.rcExpiry}T00:00:00Z`)),
      ...(ownerMismatch ? { ownerAuthorizationEvidenceId: latest.get('ownerAuthorization')!.id } : {}),
      updatedAt: now }
    if (relation.exists) tx.update(relationRef, details)
    else tx.create(relationRef, { ...details, schemaVersion: 1, createdAt: now })
    tx.update(appRef, { vehicleDraftStatus: 'pending', pendingVehicleId: vehicleId,
      revision: (body.expectedRevision as number) + 1, updatedAt: now })
    receipt(tx, receiptRef, uid, body.actionId as string, 'submitAdditionalVehicle', relationRef.path, now)
    return { revision: (body.expectedRevision as number) + 1, vehicleId }
  })
})

function futureDate(value: unknown): Timestamp {
  if (typeof value !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(value)) {
    throw new HttpsError('invalid-argument', 'Enter a future expiry date.')
  }
  const date = new Date(`${value}T00:00:00Z`)
  if (Number.isNaN(date.getTime()) || date.toISOString().slice(0, 10) !== value ||
      date.getTime() <= Date.now() || date.getTime() > Date.now() + 20 * 365.25 * 86400000) {
    throw new HttpsError('invalid-argument', 'Enter a future expiry date.')
  }
  return Timestamp.fromDate(date)
}

export const saveVehicleRenewalExpiry = onCall({ region }, async (request) => {
  const uid = phoneUid(request.auth)
  const body = input(request.data, ['actionId', 'expectedRevision', 'vehicleId', 'rcExpiry'])
  if (typeof body.vehicleId !== 'string' || !/^[a-f0-9]{32}$/.test(body.vehicleId)) {
    throw new HttpsError('invalid-argument', 'Select a vehicle.')
  }
  const expiry = futureDate(body.rcExpiry)
  const db = getFirestore()
  const appRef = db.doc(`driverApplications/${uid}`)
  const accountRef = db.doc(`accounts/${uid}`)
  const relationRef = db.doc(`driverVehicles/${uid}_${body.vehicleId}`)
  const receiptRef = db.doc(`actionReceipts/${uid}_${body.actionId}`)
  return db.runTransaction(async (tx) => {
    const [app, account, relation, saved] = await Promise.all([
      tx.get(appRef), tx.get(accountRef), tx.get(relationRef), tx.get(receiptRef),
    ])
    if (saved.exists) {
      if (saved.get('operation') !== 'saveVehicleRenewalExpiry') throw new HttpsError('already-exists', 'Action ID already used.')
      return { revision: app.get('revision') }
    }
    if (account.get('accessStatus') !== 'active' || app.get('status') !== 'approved' || relation.get('status') !== 'approved') {
      throw new HttpsError('failed-precondition', 'An approved vehicle is required.')
    }
    if (app.get('revision') !== body.expectedRevision) throw new HttpsError('aborted', 'Application changed. Refresh and try again.')
    const now = FieldValue.serverTimestamp()
    tx.update(relationRef, { proposedRcExpiry: expiry, updatedAt: now })
    tx.update(appRef, { revision: (body.expectedRevision as number) + 1, updatedAt: now })
    receipt(tx, receiptRef, uid, body.actionId as string, 'saveVehicleRenewalExpiry', relationRef.path, now)
    return { revision: (body.expectedRevision as number) + 1 }
  })
})

export const approveDocumentRenewal = onCall({ region }, async (request) => {
  const actorUid = await staff(request.auth)
  const body = input(request.data, ['driverId', 'scope', 'vehicleId', 'actionId', 'expectedRevision', 'reason'])
  const uid = driverId(body)
  if (!['photo', 'licence', 'rc'].includes(String(body.scope))) {
    throw new HttpsError('invalid-argument', 'Select a renewal scope.')
  }
  const reason = typeof body.reason === 'string' ? body.reason.trim() : ''
  if (reason.length > 500) throw new HttpsError('invalid-argument', 'Review note is too long.')
  const db = getFirestore()
  const appRef = db.doc(`driverApplications/${uid}`)
  const driverRef = db.doc(`drivers/${uid}`)
  const relationRef = body.scope === 'rc' ? db.doc(`driverVehicles/${uid}_${body.vehicleId}`) : null
  const receiptRef = db.doc(`actionReceipts/${actorUid}_${body.actionId}`)
  const evidenceQuery = db.collection('evidence').where('ownerUid', '==', uid)
  return db.runTransaction(async (tx) => {
    const [app, driver, relation, saved, evidence] = await Promise.all([
      tx.get(appRef), tx.get(driverRef), relationRef ? tx.get(relationRef) : Promise.resolve(null),
      tx.get(receiptRef), tx.get(evidenceQuery),
    ])
    if (saved.exists) {
      if (saved.get('operation') !== 'approveDocumentRenewal') throw new HttpsError('already-exists', 'Action ID already used.')
      return { revision: app.get('revision') }
    }
    if (app.get('status') !== 'approved' || driver.get('personStatus') !== 'approved' ||
        (relationRef && relation?.get('status') !== 'approved')) {
      throw new HttpsError('failed-precondition', 'Approved driver or vehicle is required.')
    }
    if (app.get('revision') !== body.expectedRevision) throw new HttpsError('aborted', 'Application changed. Refresh and try again.')
    const subject = body.scope === 'rc' ? body.vehicleId : uid
    const required = body.scope === 'photo' ? ['profilePhoto'] : body.scope === 'licence'
      ? ['licenceFront', 'licenceBack'] : ['rc']
    const latest = new Map<string, FirebaseFirestore.QueryDocumentSnapshot>()
    for (const item of evidence.docs) {
      if (item.get('subjectId') !== subject || !required.includes(item.get('kind'))) continue
      const kind = item.get('kind') as string
      const previous = latest.get(kind)
      if (!previous || ((item.get('uploadedAt') as Timestamp | undefined)?.toMillis() ?? 0) >
          ((previous.get('uploadedAt') as Timestamp | undefined)?.toMillis() ?? 0)) latest.set(kind, item)
    }
    if (required.some((kind) => latest.get(kind)?.get('reviewStatus') !== 'pending' || !latest.get(kind)?.get('supersedesId'))) {
      throw new HttpsError('failed-precondition', 'Renewal evidence is missing or awaits correction.')
    }
    const expiry = body.scope === 'licence' ? futureDate(app.get('proposedLicenceExpiry')) :
      body.scope === 'rc' ? relation?.get('proposedRcExpiry') as Timestamp | undefined : undefined
    if (body.scope === 'rc' && (!expiry || expiry.toMillis() <= Date.now())) {
      throw new HttpsError('failed-precondition', 'A proposed RC expiry is required.')
    }
    const now = FieldValue.serverTimestamp()
    for (const kind of required) tx.update(latest.get(kind)!.ref, {
      reviewStatus: 'approved', ...(expiry ? { expiresAt: expiry } : {}), updatedAt: now,
    })
    if (body.scope === 'licence') {
      tx.update(driverRef, { licenceExpiry: expiry, updatedAt: now })
      tx.update(appRef, { proposedLicenceExpiry: FieldValue.delete(),
        revision: (body.expectedRevision as number) + 1, updatedAt: now })
    } else {
      if (body.scope === 'rc') tx.update(relationRef!, { rcExpiry: expiry, proposedRcExpiry: FieldValue.delete(), updatedAt: now })
      tx.update(appRef, { revision: (body.expectedRevision as number) + 1, updatedAt: now })
    }
    audit(tx, actorUid, 'approveDocumentRenewal', body.scope === 'rc' ? relationRef!.path : driverRef.path,
      reason || `${body.scope} renewal approved`, now)
    receipt(tx, receiptRef, actorUid, body.actionId as string, 'approveDocumentRenewal', appRef.path, now)
    return { revision: (body.expectedRevision as number) + 1 }
  })
})
