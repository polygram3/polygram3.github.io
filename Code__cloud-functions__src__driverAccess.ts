import { getFirestore, Timestamp } from 'firebase-admin/firestore'
import { HttpsError, onCall } from 'firebase-functions/v2/https'

const region = 'asia-south1'

export type DriverAccess = {
  destination: 'apply' | 'status' | 'dashboard'
  status: string
  applicationStatus: string | null
  applicationRevision: number | null
  personStatus: string | null
  vehicleStatus: string | null
  vehicleType: string | null
  registrationNumber: string | null
}

export async function readDriverAccess(uid: string): Promise<DriverAccess> {
  const db = getFirestore()
  const [account, passenger, driver, application, relations] = await Promise.all([
    db.doc(`accounts/${uid}`).get(), db.doc(`passengers/${uid}`).get(),
    db.doc(`drivers/${uid}`).get(), db.doc(`driverApplications/${uid}`).get(),
    db.collection('driverVehicles').where('driverId', '==', uid).limit(50).get(),
  ])
  const personStatus = (driver.get('personStatus') as string | undefined) ?? null
  const applicationStatus = (application.get('status') as string | undefined) ?? null
  const approvedRelation = relations.docs.find((relation) => relation.get('status') === 'approved' &&
    relation.get('rcExpiry') instanceof Timestamp &&
    (relation.get('rcExpiry') as Timestamp).toMillis() > Date.now())
  const pendingRelation = relations.docs.find((relation) => relation.get('status') === 'pending')
  const relation = approvedRelation ?? pendingRelation
  const vehicle = relation ? await db.doc(`vehicles/${relation.get('vehicleId')}`).get() : null
  const vehicleStatus = (relation?.get('status') as string | undefined) ?? null
  const licenceExpiry = driver.get('licenceExpiry') as Timestamp | undefined
  const eligible = account.get('accessStatus') === 'active' && passenger.exists &&
    personStatus === 'approved' && applicationStatus === 'approved' &&
    !!approvedRelation && !!vehicle?.exists && !!licenceExpiry && licenceExpiry.toMillis() > Date.now()
  const status = account.get('accessStatus') !== 'active' ? 'restricted'
    : eligible ? 'approved'
      : applicationStatus === 'approved' ? 'eligibilityLost'
        : applicationStatus ?? 'notStarted'
  return {
    destination: eligible ? 'dashboard' : account.get('accessStatus') !== 'active' ? 'status'
      : !application.exists || applicationStatus === 'draft' ? 'apply' : 'status',
    status, applicationStatus,
    applicationRevision: (application.get('revision') as number | undefined) ?? null,
    personStatus, vehicleStatus,
    vehicleType: (vehicle?.get('type') as string | undefined) ?? null,
    registrationNumber: (vehicle?.get('registrationNumber') as string | undefined) ?? null,
  }
}

export const getDriverAccess = onCall({ region }, async (request) => {
  if (!request.auth) throw new HttpsError('unauthenticated', 'Sign in to continue.')
  if (request.auth.token.firebase?.sign_in_provider !== 'phone') {
    throw new HttpsError('permission-denied', 'A phone account is required.')
  }
  const account = await getFirestore().doc(`accounts/${request.auth.uid}`).get()
  const passenger = await getFirestore().doc(`passengers/${request.auth.uid}`).get()
  if (!account.exists || !passenger.exists) {
    throw new HttpsError('failed-precondition', 'Complete passenger setup first.')
  }
  return readDriverAccess(request.auth.uid)
})
