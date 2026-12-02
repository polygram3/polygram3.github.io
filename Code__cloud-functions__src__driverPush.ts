import { createHash } from 'node:crypto'
import { applicationDefault, getApp, getApps, initializeApp } from 'firebase-admin/app'
import { getMessaging } from 'firebase-admin/messaging'
import { FieldValue, getFirestore } from 'firebase-admin/firestore'
import { onDocumentCreated } from 'firebase-functions/v2/firestore'
import { HttpsError, onCall } from 'firebase-functions/v2/https'
import { logger } from 'firebase-functions'

const region = 'asia-south1'
const tokenCollection = 'driverPushTokens'
const maxTokens = 500
const localFcmAppName = 'm05-local-fcm-test'
const localFcmProject = 'safarsaathi-ridepooling'

export function localEmulator(): boolean {
  return process.env.FUNCTIONS_EMULATOR === 'true' || Boolean(process.env.FIRESTORE_EMULATOR_HOST)
}

export function localTestMessaging() {
  const localProject = process.env.GCLOUD_PROJECT ?? process.env.GCP_PROJECT ?? getApp().options.projectId
  if (process.env.FUNCTIONS_EMULATOR !== 'true' || !process.env.FIRESTORE_EMULATOR_HOST ||
      localProject !== 'demo-safarsaathi' ||
      process.env.SAFARSAATHI_EMULATOR_FCM_PROJECT !== localFcmProject) return null
  const app = getApps().find((candidate) => candidate.name === localFcmAppName) ?? initializeApp({
    credential: applicationDefault(), projectId: localFcmProject,
  }, localFcmAppName)
  return getMessaging(app)
}

function tokenFrom(value: unknown): string {
  if (typeof value !== 'string' || value.length < 32 || value.length > 4096 || /\s/.test(value)) {
    throw new HttpsError('invalid-argument', 'A valid device token is required.')
  }
  return value
}

function tokenRef(token: string) {
  return getFirestore().doc(`${tokenCollection}/${createHash('sha256').update(token).digest('hex')}`)
}

function phoneUid(auth: { uid: string; token: { firebase?: { sign_in_provider?: string } } } | undefined): string {
  if (!auth) throw new HttpsError('unauthenticated', 'Sign in to continue.')
  if (auth.token.firebase?.sign_in_provider !== 'phone') {
    throw new HttpsError('permission-denied', 'A phone account is required.')
  }
  return auth.uid
}

export const registerDriverPushToken = onCall({ region }, async (request) => {
  const uid = phoneUid(request.auth)
  const data = request.data as { token?: unknown; androidEmulator?: unknown } | null
  if (!data || Object.keys(data).some((key) => !['token', 'androidEmulator'].includes(key)) ||
      (data.androidEmulator !== undefined &&
        (data.androidEmulator !== true || process.env.FUNCTIONS_EMULATOR !== 'true'))) {
    throw new HttpsError('invalid-argument', 'Unexpected token input.')
  }
  const token = tokenFrom(data.token)
  const db = getFirestore()
  const [account, driver] = await Promise.all([
    db.doc(`accounts/${uid}`).get(), db.doc(`drivers/${uid}`).get(),
  ])
  if (account.get('accessStatus') !== 'active' || driver.get('personStatus') !== 'approved') {
    throw new HttpsError('permission-denied', 'Driver alerts are unavailable.')
  }
  await tokenRef(token).set({ uid, token, androidEmulator: data.androidEmulator === true,
    updatedAt: FieldValue.serverTimestamp(), schemaVersion: 1 })
  return { registered: true }
})

export const unregisterDriverPushToken = onCall({ region }, async (request) => {
  const uid = phoneUid(request.auth)
  const data = request.data as { token?: unknown } | null
  if (!data || Object.keys(data).some((key) => key !== 'token')) {
    throw new HttpsError('invalid-argument', 'Unexpected token input.')
  }
  const ref = tokenRef(tokenFrom(data.token))
  const existing = await ref.get()
  if (existing.get('uid') === uid) await ref.delete()
  return { registered: false }
})

export function rideRequestPushData(requestId: string, driverId: string, acceptBy: number, now: number) {
  const ttl = Math.max(0, acceptBy - now)
  if (!requestId || !driverId || ttl <= 0) return null
  return { ttl, data: { type: 'ride_request', requestId, driverId, acceptBy: String(acceptBy) } }
}

/** Firestore creation is the durable event: callable retries cannot create a second push event. */
export const notifyDriverOfRideRequest = onDocumentCreated({
  document: 'rideRequests/{requestId}', region, retry: true,
}, async (event) => {
  // The local suite has no FCM emulator. Explicit test mode uses live FCM transport,
  // but reads requests and emulator-device tokens only from the synthetic local project.
  const emulator = localEmulator()
  const messaging = emulator ? localTestMessaging() : getMessaging()
  if (!messaging) return
  const requestId = event.params.requestId
  const db = getFirestore()
  const request = await db.doc(`rideRequests/${requestId}`).get()
  const driverId = request.get('driverId') as string | undefined
  const acceptBy = request.get('acceptBy')?.toMillis?.() as number | undefined
  if (request.get('status') !== 'pending' || !driverId || !acceptBy) return
  const push = rideRequestPushData(requestId, driverId, acceptBy, Date.now())
  if (!push) return
  let tokenQuery = db.collection(tokenCollection).where('uid', '==', driverId)
  if (emulator) tokenQuery = tokenQuery.where('androidEmulator', '==', true)
  const registered = await tokenQuery.limit(maxTokens).get()
  if (registered.empty) return
  const tokens = registered.docs.map((doc) => doc.get('token') as string)
  const response = await messaging.sendEachForMulticast({
    tokens, data: push.data,
    android: { priority: 'high', ttl: push.ttl, restrictedPackageName: 'com.safarsaathi.rides' },
  })
  const invalid = response.responses.flatMap((result, index) =>
    result.error?.code === 'messaging/registration-token-not-registered' ||
    result.error?.code === 'messaging/invalid-registration-token' ? [registered.docs[index]!.ref] : [])
  if (invalid.length) await Promise.all(invalid.map((ref) => ref.delete()))
  if (response.failureCount > invalid.length) {
    logger.error('Driver ride request push failed', { requestId, failures: response.failureCount })
    throw new Error('Driver ride request push failed.')
  }
})
