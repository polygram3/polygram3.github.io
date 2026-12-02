import { initializeApp } from 'firebase-admin/app'
import { FieldValue, getFirestore } from 'firebase-admin/firestore'
import { HttpsError, onCall } from 'firebase-functions/v2/https'
import { getDriverAccess, readDriverAccess } from './driverAccess'

initializeApp()
const db = getFirestore()
const region = 'asia-south1'
const languages = new Set(['en', 'hi', 'as'])

function uidOf(auth: { uid: string } | undefined): string {
  if (!auth) throw new HttpsError('unauthenticated', 'Sign in to continue.')
  return auth.uid
}

function actionIdOf(data: unknown): string {
  const actionId = (data as { actionId?: unknown })?.actionId
  if (typeof actionId !== 'string' || !/^[a-zA-Z0-9-]{16,64}$/.test(actionId)) {
    throw new HttpsError('invalid-argument', 'A valid action ID is required.')
  }
  return actionId
}

function languageOf(data: unknown): 'en' | 'hi' | 'as' {
  const language = (data as { language?: unknown })?.language
  if (typeof language !== 'string' || !languages.has(language)) {
    throw new HttpsError('invalid-argument', 'Unsupported language.')
  }
  return language as 'en' | 'hi' | 'as'
}

function phoneProvider(auth: { token: { firebase?: { sign_in_provider?: string } } }): void {
  if (auth.token.firebase?.sign_in_provider !== 'phone') {
    throw new HttpsError('permission-denied', 'A phone account is required.')
  }
}

async function requireStaff(auth: { uid: string; token: { firebase?: { sign_in_provider?: string } } } | undefined): Promise<string> {
  const uid = uidOf(auth)
  if (auth?.token.firebase?.sign_in_provider !== 'password') {
    throw new HttpsError('permission-denied', 'Staff sign-in is required.')
  }
  const [account, staff] = await Promise.all([
    db.doc(`accounts/${uid}`).get(), db.doc(`staffAccounts/${uid}`).get(),
  ])
  if (account.get('accessStatus') !== 'active' ||
      staff.get('enabled') !== true || staff.get('role') !== 'admin') {
    throw new HttpsError('permission-denied', 'Staff access is unavailable.')
  }
  return uid
}

export const getM01State = onCall({ region }, async (request) => {
  const uid = uidOf(request.auth)
  phoneProvider(request.auth!)
  const accountRef = db.doc(`accounts/${uid}`)
  const passengerRef = db.doc(`passengers/${uid}`)
  const initialLanguage = (() => {
    const value = (request.data as { deviceLanguage?: unknown })?.deviceLanguage
    return typeof value === 'string' && languages.has(value) ? value : 'en'
  })()

  await db.runTransaction(async (transaction) => {
    const account = await transaction.get(accountRef)
    if (!account.exists) {
      transaction.create(accountRef, {
        uid,
        authProvider: 'phone',
        accessStatus: 'active',
        preferredLanguage: initialLanguage,
        schemaVersion: 1,
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      })
    }
  })

  const [account, passenger] = await Promise.all([
    accountRef.get(), passengerRef.get(),
  ])
  const status = account.get('accessStatus')
  if (status === 'deleted' || status === 'deleting') {
    throw new HttpsError('permission-denied', 'This account cannot start new work.')
  }
  return {
    accessStatus: status,
    preferredLanguage: account.get('preferredLanguage') ?? initialLanguage,
    displayName: passenger.get('displayName') ?? null,
    driverStatus: passenger.exists ? (await readDriverAccess(uid)).status : null,
  }
})

export { getDriverAccess }
export { reverseGeocodeRidePoint } from './reverseGeocode.js'

export const savePassengerName = onCall({ region }, async (request) => {
  const uid = uidOf(request.auth)
  phoneProvider(request.auth!)
  const actionId = actionIdOf(request.data)
  const rawName = (request.data as { name?: unknown }).name
  const name = typeof rawName === 'string' ? rawName.trim().replace(/\s+/g, ' ') : ''
  if (!name || name.length > 80) throw new HttpsError('invalid-argument', 'Enter a valid name.')
  const accountRef = db.doc(`accounts/${uid}`)
  const passengerRef = db.doc(`passengers/${uid}`)
  const receiptRef = db.doc(`actionReceipts/${uid}_${actionId}`)
  return db.runTransaction(async (transaction) => {
    const [account, passenger, receipt] = await Promise.all([
      transaction.get(accountRef), transaction.get(passengerRef), transaction.get(receiptRef),
    ])
    if (receipt.exists) return { status: 'committed', displayName: passenger.get('displayName') }
    if (!account.exists || account.get('accessStatus') !== 'active') {
      throw new HttpsError('permission-denied', 'Account access is unavailable.')
    }
    if (passenger.exists) {
      throw new HttpsError('failed-precondition', 'Passenger profile already exists.')
    }
    transaction.create(passengerRef, {
      uid, displayName: name, schemaVersion: 1,
      createdAt: FieldValue.serverTimestamp(), updatedAt: FieldValue.serverTimestamp(),
    })
    transaction.create(receiptRef, {
      uid, actionId, operation: 'savePassengerName', resultRef: passengerRef.path,
      status: 'committed', schemaVersion: 1,
      createdAt: FieldValue.serverTimestamp(), updatedAt: FieldValue.serverTimestamp(),
    })
    return { status: 'committed', displayName: name }
  })
})

export const saveLanguage = onCall({ region }, async (request) => {
  const uid = uidOf(request.auth)
  phoneProvider(request.auth!)
  const actionId = actionIdOf(request.data)
  const language = languageOf(request.data)
  const accountRef = db.doc(`accounts/${uid}`)
  const receiptRef = db.doc(`actionReceipts/${uid}_${actionId}`)
  return db.runTransaction(async (transaction) => {
    const [account, receipt] = await Promise.all([
      transaction.get(accountRef), transaction.get(receiptRef),
    ])
    if (receipt.exists) return { status: 'committed', language: account.get('preferredLanguage') }
    if (!account.exists || !['active', 'restricted'].includes(account.get('accessStatus'))) {
      throw new HttpsError('permission-denied', 'Account access is unavailable.')
    }
    transaction.update(accountRef, {
      preferredLanguage: language, updatedAt: FieldValue.serverTimestamp(),
    })
    transaction.create(receiptRef, {
      uid, actionId, operation: 'saveLanguage', resultRef: accountRef.path,
      status: 'committed', schemaVersion: 1,
      createdAt: FieldValue.serverTimestamp(), updatedAt: FieldValue.serverTimestamp(),
    })
    return { status: 'committed', language }
  })
})

export const getStaffAccess = onCall({ region }, async (request) => {
  await requireStaff(request.auth)
  return { authorized: true }
})

export const getDriverApplication = onCall({ region }, async (request) => {
  const uid = uidOf(request.auth)
  phoneProvider(request.auth!)
  const [account, application] = await Promise.all([
    db.doc(`accounts/${uid}`).get(), db.doc(`driverApplications/${uid}`).get(),
  ])
  if (account.get('accessStatus') !== 'active' && account.get('accessStatus') !== 'restricted') {
    throw new HttpsError('permission-denied', 'Account access is unavailable.')
  }
  return {
    status: application.exists ? application.get('status') : null,
    revision: application.exists ? application.get('revision') : null,
  }
})

export const startDriverApplication = onCall({ region }, async (request) => {
  const uid = uidOf(request.auth)
  phoneProvider(request.auth!)
  const actionId = actionIdOf(request.data)
  if (Object.keys(request.data as Record<string, unknown>).some((key) => key !== 'actionId')) {
    throw new HttpsError('invalid-argument', 'Unexpected application input.')
  }
  const accountRef = db.doc(`accounts/${uid}`)
  const passengerRef = db.doc(`passengers/${uid}`)
  const driverRef = db.doc(`drivers/${uid}`)
  const applicationRef = db.doc(`driverApplications/${uid}`)
  const receiptRef = db.doc(`actionReceipts/${uid}_${actionId}`)
  return db.runTransaction(async (transaction) => {
    const [account, passenger, driver, application, receipt] = await Promise.all([
      transaction.get(accountRef), transaction.get(passengerRef), transaction.get(driverRef),
      transaction.get(applicationRef), transaction.get(receiptRef),
    ])
    if (receipt.exists) {
      if (receipt.get('operation') !== 'startDriverApplication') {
        throw new HttpsError('already-exists', 'Action ID was used for another operation.')
      }
      return { status: application.get('status'), revision: application.get('revision') }
    }
    if (account.get('accessStatus') !== 'active' || !passenger.exists) {
      throw new HttpsError('failed-precondition', 'Set up an active passenger account first.')
    }
    if (application.exists || driver.exists) {
      if (!application.exists || !driver.exists) {
        throw new HttpsError('failed-precondition', 'Driver profile needs support review.')
      }
      return { status: application.get('status'), revision: application.get('revision') }
    }
    const now = FieldValue.serverTimestamp()
    transaction.create(driverRef, {
      uid, personStatus: 'applicant', schemaVersion: 1, createdAt: now, updatedAt: now,
    })
    transaction.create(applicationRef, {
      driverId: uid, status: 'draft', revision: 1, schemaVersion: 1,
      createdAt: now, updatedAt: now,
    })
    transaction.create(receiptRef, {
      uid, actionId, operation: 'startDriverApplication', resultRef: applicationRef.path,
      status: 'committed', schemaVersion: 1, createdAt: now, updatedAt: now,
    })
    return { status: 'draft', revision: 1 }
  })
})

export const listDriverApplications = onCall({ region }, async (request) => {
  const actorUid = await requireStaff(request.auth)
  const snapshot = await db.collection('driverApplications').orderBy('updatedAt', 'desc').limit(50).get()
  const passengers = snapshot.empty ? [] : await db.getAll(
    ...snapshot.docs.map((doc) => db.doc(`passengers/${doc.id}`)),
  )
  await db.collection('adminAudit').add({
    actorUid, action: 'listDriverApplications', targetPath: 'driverApplications',
    at: FieldValue.serverTimestamp(), reason: 'Application intake queue',
    accessPurpose: 'driverOnboarding', schemaVersion: 1, updatedAt: FieldValue.serverTimestamp(),
  })
  return {
    applications: snapshot.docs.map((doc, index) => ({
      driverId: doc.id,
      displayName: passengers[index]?.get('displayName') ?? null,
      status: doc.get('status'),
      vehicleDraftStatus: doc.get('vehicleDraftStatus') ?? null,
      revision: doc.get('revision'),
      submittedAt: doc.get('submittedAt')?.toDate().toISOString() ?? null,
    })),
  }
})

export {
  getM02Draft, uploadDriverEvidence,
  saveDriverIdentity, saveVehicleDraft, submitDriverApplication,
} from './m02.js'

export { getDriverReview, getEvidencePreview, approveDriverPerson, approveDriverVehicle } from './m02Review.js'
export { requestDriverCorrection, rejectDriverReview, reopenDriverApplication,
  beginAdditionalVehicle, submitAdditionalVehicle, saveVehicleRenewalExpiry,
  approveDocumentRenewal } from './m02Lifecycle.js'
export { listStaffServiceTowns, saveServiceTown, listEnabledServiceTowns,
  checkPickupServiceArea } from './serviceTowns.js'
export { getDriverWorkState, issueFreePass, startDutyShift, takeDutyBreak, endDutyShift,
  heartbeatDuty, listPublicDrivers, getStaffPassConfiguration } from './driverDuty.js'
export { createRideRequest, getRideRequest, getMyRideRequest, listIncomingRideRequests,
  respondRideRequest, cancelRideRequest } from './m05.js'
export { getFareAgreement, getMyM06Booking, submitFareOffer, acceptFareOffer, issueCallToken,
  heartbeatCallSession, closeCallSession, sweepFareAgreements } from './m06.js'
export { registerDriverPushToken, unregisterDriverPushToken,
  notifyDriverOfRideRequest } from './driverPush.js'
export { registerCallPushToken, unregisterCallPushToken, notifyRideCall } from './m06Push.js'
export { getRideBooking, getMyRideBooking, getRidePickupPin, updateRideLocation,
  actOnRideBooking, createRideIssue, getMyRideIssue } from './m07.js'
