import { createHash } from 'node:crypto'
import { getMessaging } from 'firebase-admin/messaging'
import { FieldValue, getFirestore } from 'firebase-admin/firestore'
import { onDocumentWritten } from 'firebase-functions/v2/firestore'
import { HttpsError, onCall } from 'firebase-functions/v2/https'
import { logger } from 'firebase-functions'
import { localEmulator, localTestMessaging } from './driverPush.js'

const region = 'asia-south1'
const collection = 'callPushTokens'
function uidOf(auth: { uid: string; token: { firebase?: { sign_in_provider?: string } } } | undefined) {
  if (!auth) throw new HttpsError('unauthenticated', 'Sign in to continue.')
  if (auth.token.firebase?.sign_in_provider !== 'phone') throw new HttpsError('permission-denied', 'A phone account is required.')
  return auth.uid
}
function tokenOf(data: unknown) {
  if (!data || typeof data !== 'object' || Array.isArray(data) ||
      Object.keys(data).some((key) => !['token', 'androidEmulator'].includes(key))) {
    throw new HttpsError('invalid-argument', 'Unexpected token input.')
  }
  const raw = data as { token?: unknown; androidEmulator?: unknown }
  if (typeof raw.token !== 'string' || raw.token.length < 32 || raw.token.length > 4096 || /\s/.test(raw.token) ||
      raw.androidEmulator !== undefined && (raw.androidEmulator !== true || process.env.FUNCTIONS_EMULATOR !== 'true')) {
    throw new HttpsError('invalid-argument', 'Invalid device token.')
  }
  return { token: raw.token, androidEmulator: raw.androidEmulator === true }
}
function tokenRef(token: string) {
  return getFirestore().doc(`${collection}/${createHash('sha256').update(token).digest('hex')}`)
}
export const registerCallPushToken = onCall({ region }, async (request) => {
  const uid = uidOf(request.auth), data = tokenOf(request.data)
  const account = await getFirestore().doc(`accounts/${uid}`).get()
  if (account.get('accessStatus') !== 'active') throw new HttpsError('permission-denied', 'Call alerts are unavailable.')
  await tokenRef(data.token).set({ uid, token: data.token, androidEmulator: data.androidEmulator,
    updatedAt: FieldValue.serverTimestamp(), schemaVersion: 1 })
  return { registered: true }
})
export const unregisterCallPushToken = onCall({ region }, async (request) => {
  const uid = uidOf(request.auth), data = tokenOf(request.data)
  const ref = tokenRef(data.token), existing = await ref.get()
  if (existing.get('uid') === uid) await ref.delete()
  return { registered: false }
})

/** A durable call-session change creates one opaque participant alert per session. */
export const notifyRideCall = onDocumentWritten({ document: 'callSessions/{callId}', region, retry: true }, async (event) => {
  const after = event.data?.after, before = event.data?.before
  if (!after?.exists || after.get('status') !== 'ringing' ||
      after.get('sessionId') === before?.get('sessionId')) return
  const emulator = localEmulator(), messaging = emulator ? localTestMessaging() : getMessaging()
  if (!messaging) return
  const requestId = after.get('contextId'), sessionId = after.get('sessionId')
  const initiatedBy = after.get('initiatedBy')
  const participants = after.get('participantUids') as unknown
  if (after.get('contextType') !== 'ride' || typeof requestId !== 'string' ||
      !/^[A-Za-z0-9_-]{1,128}$/.test(requestId) || typeof sessionId !== 'string' ||
      !Array.isArray(participants) || participants.length !== 2 ||
      participants.some((uid) => typeof uid !== 'string')) return
  const recipient = participants.find((uid) => uid !== initiatedBy) as string | undefined
  if (!recipient) return
  const ride = await getFirestore().doc(`rideRequests/${requestId}`).get()
  if (ride.get('status') !== 'accepted' && ride.get('status') !== 'booked' ||
      ![ride.get('passengerId'), ride.get('driverId')].includes(recipient)) return
  let query = getFirestore().collection(collection).where('uid', '==', recipient)
  if (emulator) query = query.where('androidEmulator', '==', true)
  const registered = await query.limit(20).get()
  if (registered.empty) return
  const result = await messaging.sendEachForMulticast({
    tokens: registered.docs.map((doc) => doc.get('token') as string),
    data: { type: 'ride_call', requestId, recipientUid: recipient, sessionId },
    android: { priority: 'high', ttl: 45_000, restrictedPackageName: 'com.safarsaathi.rides' },
  })
  const invalid = result.responses.flatMap((response, index) =>
    response.error?.code === 'messaging/registration-token-not-registered' ||
    response.error?.code === 'messaging/invalid-registration-token' ? [registered.docs[index]!.ref] : [])
  if (invalid.length) await Promise.all(invalid.map((ref) => ref.delete()))
  if (result.failureCount > invalid.length) {
    logger.error('Private ride call alert failed', { requestId, failures: result.failureCount })
    throw new Error('Private ride call alert failed.')
  }
})
