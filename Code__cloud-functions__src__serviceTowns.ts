import { createHash, randomUUID } from 'node:crypto'
import { FieldValue, getFirestore } from 'firebase-admin/firestore'
import { HttpsError, onCall } from 'firebase-functions/v2/https'

const region = 'asia-south1'
type Vertex = { lat: number; lng: number }
export type TownBoundary = { vertices: Vertex[] }
type Service = 'eRickshaw' | 'carpool'

function object(value: unknown, keys: string[]): Record<string, unknown> {
  if (!value || typeof value !== 'object' || Array.isArray(value) ||
      Object.keys(value).some((key) => !keys.includes(key))) {
    throw new HttpsError('invalid-argument', 'Unexpected town input.')
  }
  return value as Record<string, unknown>
}

function actionId(value: unknown): string {
  if (typeof value !== 'string' || !/^[A-Za-z0-9-]{16,64}$/.test(value)) {
    throw new HttpsError('invalid-argument', 'A valid action ID is required.')
  }
  return value
}

function townName(value: unknown) {
  if (typeof value !== 'string') throw new HttpsError('invalid-argument', 'Enter a town name.')
  const name = value.trim().replace(/\s+/g, ' ').normalize('NFKC')
  if (name.length < 2 || name.length > 80 || /[\p{C}<>\\/]/u.test(name)) {
    throw new HttpsError('invalid-argument', 'Enter a town name of 2–80 characters.')
  }
  return { name, key: name.toLocaleLowerCase('en-IN') }
}

function vertex(value: unknown): Vertex {
  const item = object(value, ['lat', 'lng'])
  if (typeof item.lat !== 'number' || typeof item.lng !== 'number' ||
      !Number.isFinite(item.lat) || !Number.isFinite(item.lng) ||
      item.lat < -90 || item.lat > 90 || item.lng < -180 || item.lng > 180) {
    throw new HttpsError('invalid-argument', 'Boundary coordinates are invalid.')
  }
  return { lat: item.lat, lng: item.lng }
}

function cross(a: Vertex, b: Vertex, c: Vertex) {
  return (b.lng - a.lng) * (c.lat - a.lat) - (b.lat - a.lat) * (c.lng - a.lng)
}

function onSegment(a: Vertex, b: Vertex, p: Vertex) {
  return Math.abs(cross(a, b, p)) < 1e-10 &&
    p.lng >= Math.min(a.lng, b.lng) - 1e-10 && p.lng <= Math.max(a.lng, b.lng) + 1e-10 &&
    p.lat >= Math.min(a.lat, b.lat) - 1e-10 && p.lat <= Math.max(a.lat, b.lat) + 1e-10
}

function intersects(a: Vertex, b: Vertex, c: Vertex, d: Vertex) {
  const abC = cross(a, b, c)
  const abD = cross(a, b, d)
  const cdA = cross(c, d, a)
  const cdB = cross(c, d, b)
  if ((abC > 0) !== (abD > 0) && (cdA > 0) !== (cdB > 0)) return true
  return onSegment(a, b, c) || onSegment(a, b, d) || onSegment(c, d, a) || onSegment(c, d, b)
}

export function validateTownBoundary(value: unknown): TownBoundary {
  const body = object(value, ['vertices'])
  if (!Array.isArray(body.vertices) || body.vertices.length < 3 || body.vertices.length > 60) {
    throw new HttpsError('invalid-argument', 'Define a boundary with 3–60 points.')
  }
  const vertices = body.vertices.map(vertex)
  const keys = new Set(vertices.map((p) => `${p.lat.toFixed(8)},${p.lng.toFixed(8)}`))
  if (keys.size !== vertices.length) throw new HttpsError('invalid-argument', 'Boundary points must be distinct.')
  const latitudes = vertices.map((p) => p.lat)
  const longitudes = vertices.map((p) => p.lng)
  if (Math.max(...latitudes) - Math.min(...latitudes) > 1 ||
      Math.max(...longitudes) - Math.min(...longitudes) > 1) {
    throw new HttpsError('invalid-argument', 'Town boundary is too large.')
  }
  const area = vertices.reduce((sum, point, index) => {
    const next = vertices[(index + 1) % vertices.length]!
    return sum + point.lng * next.lat - next.lng * point.lat
  }, 0)
  if (Math.abs(area) < 1e-8) throw new HttpsError('invalid-argument', 'Town boundary has no usable area.')
  for (let i = 0; i < vertices.length; i++) {
    for (let j = i + 1; j < vertices.length; j++) {
      if (j === i + 1 || (i === 0 && j === vertices.length - 1)) continue
      if (intersects(vertices[i]!, vertices[(i + 1) % vertices.length]!,
        vertices[j]!, vertices[(j + 1) % vertices.length]!)) {
        throw new HttpsError('invalid-argument', 'Town boundary crosses itself.')
      }
    }
  }
  return { vertices }
}

export function pointInTownBoundary(point: Vertex, boundary: TownBoundary): boolean {
  let inside = false
  const vertices = boundary.vertices
  for (let i = 0, j = vertices.length - 1; i < vertices.length; j = i++) {
    const a = vertices[j]!
    const b = vertices[i]!
    if (onSegment(a, b, point)) return true
    if ((a.lat > point.lat) !== (b.lat > point.lat) &&
        point.lng < (b.lng - a.lng) * (point.lat - a.lat) / (b.lat - a.lat) + a.lng) inside = !inside
  }
  return inside
}

async function requireStaff(auth: { uid: string; token: { firebase?: { sign_in_provider?: string } } } | undefined) {
  if (!auth) throw new HttpsError('unauthenticated', 'Sign in to continue.')
  if (auth.token.firebase?.sign_in_provider !== 'password') throw new HttpsError('permission-denied', 'Staff sign-in is required.')
  const db = getFirestore()
  const [account, staff] = await Promise.all([
    db.doc(`accounts/${auth.uid}`).get(), db.doc(`staffAccounts/${auth.uid}`).get(),
  ])
  if (account.get('accessStatus') !== 'active' || staff.get('enabled') !== true || staff.get('role') !== 'admin') {
    throw new HttpsError('permission-denied', 'Staff access is unavailable.')
  }
  return auth.uid
}

async function requirePhone(auth: { uid: string; token: { firebase?: { sign_in_provider?: string } } } | undefined) {
  if (!auth) throw new HttpsError('unauthenticated', 'Sign in to continue.')
  if (auth.token.firebase?.sign_in_provider !== 'phone') throw new HttpsError('permission-denied', 'A phone account is required.')
  const account = await getFirestore().doc(`accounts/${auth.uid}`).get()
  if (account.get('accessStatus') !== 'active') throw new HttpsError('permission-denied', 'Account access is unavailable.')
  return auth.uid
}

function serviceOf(value: unknown): Service {
  if (value !== 'eRickshaw' && value !== 'carpool') {
    throw new HttpsError('invalid-argument', 'Choose a service.')
  }
  return value
}

const townView = (doc: FirebaseFirestore.QueryDocumentSnapshot | FirebaseFirestore.DocumentSnapshot) => ({
  townId: doc.id,
  name: doc.get('name') as string,
  version: doc.get('version') as number,
  eRickshawEnabled: doc.get('eRickshawEnabled') === true,
  carpoolEnabled: doc.get('carpoolEnabled') === true,
  boundary: doc.get('boundary') as TownBoundary,
  updatedAt: doc.get('updatedAt')?.toDate().toISOString() ?? null,
})

export const listStaffServiceTowns = onCall({ region }, async (request) => {
  await requireStaff(request.auth)
  const snapshot = await getFirestore().collection('serviceTowns').orderBy('nameKey').limit(101).get()
  if (snapshot.size > 100) throw new HttpsError('resource-exhausted', 'Town list exceeds the supported pilot size.')
  return { towns: snapshot.docs.map(townView) }
})

export const saveServiceTown = onCall({ region }, async (request) => {
  const actorUid = await requireStaff(request.auth)
  const data = object(request.data, ['actionId', 'townId', 'expectedVersion', 'name', 'boundary',
    'eRickshawEnabled', 'carpoolEnabled'])
  const id = actionId(data.actionId)
  const { name, key } = townName(data.name)
  const boundary = validateTownBoundary(data.boundary)
  if (typeof data.eRickshawEnabled !== 'boolean' || typeof data.carpoolEnabled !== 'boolean') {
    throw new HttpsError('invalid-argument', 'Set both service choices.')
  }
  const creating = data.townId === undefined
  if (!creating && (typeof data.townId !== 'string' || !/^[A-Za-z0-9_-]{1,128}$/.test(data.townId))) {
    throw new HttpsError('invalid-argument', 'Invalid town ID.')
  }
  if (creating ? data.expectedVersion !== undefined :
      typeof data.expectedVersion !== 'number' || !Number.isInteger(data.expectedVersion) || data.expectedVersion < 1) {
    throw new HttpsError('invalid-argument', 'Invalid town version.')
  }
  const db = getFirestore()
  const townId = creating ? randomUUID() : data.townId as string
  const townRef = db.doc(`serviceTowns/${townId}`)
  const nameId = createHash('sha256').update(key).digest('hex')
  const nameRef = db.doc(`serviceTownNames/${nameId}`)
  const receiptRef = db.doc(`actionReceipts/${actorUid}_${id}`)
  const auditRef = db.collection('adminAudit').doc()
  return db.runTransaction(async (tx) => {
    const [town, nameRecord, receipt] = await Promise.all([
      tx.get(townRef), tx.get(nameRef), tx.get(receiptRef),
    ])
    if (receipt.exists) {
      if (receipt.get('operation') !== 'saveServiceTown') throw new HttpsError('already-exists', 'Action ID already used.')
      return { townId: receipt.get('townId'), version: receipt.get('version') }
    }
    if (creating ? town.exists : !town.exists || town.get('version') !== data.expectedVersion) {
      throw new HttpsError('aborted', 'Town changed. Refresh and try again.')
    }
    if (nameRecord.exists && nameRecord.get('townId') !== townId) {
      throw new HttpsError('already-exists', 'A town with this name already exists.')
    }
    const oldNameKey = town.get('nameKey') as string | undefined
    const oldNameRef = oldNameKey && oldNameKey !== key ? db.doc(`serviceTownNames/${createHash('sha256').update(oldNameKey).digest('hex')}`) : null
    if (oldNameRef) await tx.get(oldNameRef)
    const version = creating ? 1 : (data.expectedVersion as number) + 1
    const now = FieldValue.serverTimestamp()
    const values = { name, nameKey: key, boundary,
      eRickshawEnabled: data.eRickshawEnabled, carpoolEnabled: data.carpoolEnabled,
      version, updatedAt: now }
    if (creating) tx.create(townRef, { ...values, schemaVersion: 1, createdAt: now })
    else tx.update(townRef, values)
    if (!nameRecord.exists) tx.create(nameRef, { townId, nameKey: key, schemaVersion: 1,
      createdAt: now, updatedAt: now })
    if (oldNameRef) tx.delete(oldNameRef)
    tx.create(auditRef, { actorUid, action: creating ? 'createServiceTown' : 'updateServiceTown',
      targetPath: townRef.path, reason: 'Staff service-area configuration', at: now,
      schemaVersion: 1, updatedAt: now })
    tx.create(receiptRef, { uid: actorUid, actionId: id, operation: 'saveServiceTown',
      resultRef: townRef.path, townId, version, status: 'committed', schemaVersion: 1,
      createdAt: now, updatedAt: now })
    return { townId, version }
  })
})

export const listEnabledServiceTowns = onCall({ region }, async (request) => {
  await requirePhone(request.auth)
  const data = object(request.data, ['service'])
  const service = serviceOf(data.service)
  const flag = service === 'eRickshaw' ? 'eRickshawEnabled' : 'carpoolEnabled'
  const snapshot = await getFirestore().collection('serviceTowns').where(flag, '==', true).limit(101).get()
  if (snapshot.size > 100) throw new HttpsError('resource-exhausted', 'Town list exceeds the supported pilot size.')
  return { towns: snapshot.docs.map(townView).sort((a, b) => a.name.localeCompare(b.name, 'en-IN')) }
})

export const checkPickupServiceArea = onCall({ region }, async (request) => {
  await requirePhone(request.auth)
  const data = object(request.data, ['lat', 'lng'])
  const point = vertex(data)
  const snapshot = await getFirestore().collection('serviceTowns').where('eRickshawEnabled', '==', true).limit(101).get()
  if (snapshot.size > 100) throw new HttpsError('resource-exhausted', 'Town list exceeds the supported pilot size.')
  const matches = snapshot.docs.filter((doc) => pointInTownBoundary(point, doc.get('boundary') as TownBoundary))
  return { eligible: matches.length > 0, towns: matches.map((doc) => ({ townId: doc.id, name: doc.get('name') })) }
})

export async function requireEnabledTown(townId: string, service: Service) {
  if (!/^[A-Za-z0-9_-]{1,128}$/.test(townId)) throw new HttpsError('invalid-argument', 'Invalid town ID.')
  const town = await getFirestore().doc(`serviceTowns/${townId}`).get()
  const flag = service === 'eRickshaw' ? 'eRickshawEnabled' : 'carpoolEnabled'
  if (!town.exists || town.get(flag) !== true) throw new HttpsError('failed-precondition', 'Service is not enabled in this town.')
  return town
}
