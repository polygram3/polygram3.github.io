import { httpsCallable, type Functions } from 'firebase/functions'

export interface DriverApplicationSummary {
  driverId: string
  displayName: string | null
  status: 'draft' | 'pending' | 'needsCorrection' | 'approved' | 'rejected' | 'reopened'
  vehicleDraftStatus: 'draft' | 'pending' | 'approved' | 'rejected' | null
  revision: number
  submittedAt: string | null
}

export interface ReviewEvidence {
  evidenceId: string
  kind: string
  subjectId: string
  reviewStatus: string
  reviewerReason: string | null
  uploadedAt: string | null
}

export interface DriverReview {
  driverId: string
  displayName: string | null
  status: string
  revision: number
  submittedAt: string | null
  personStatus: string
  licenceExpiry: string | null
  proposedLicenceExpiry: string | null
  rejectionReason: string | null
  vehicle: {
    vehicleId: string
    status: string
    type: string
    registrationNumber: string
    registeredOwner: string
    claimedOwner: string
    ownerAuthorizationRequired: boolean
    capacity: number | null
    rcExpiry: string | null
    proposedRcExpiry: string | null
    evidenceSubjectId: string
    reason: string | null
  } | null
  vehicles: NonNullable<DriverReview['vehicle']>[]
  evidence: ReviewEvidence[]
}

export async function listDriverApplications(functions: Functions): Promise<DriverApplicationSummary[]> {
  const callable = httpsCallable<undefined, { applications: DriverApplicationSummary[] }>(
    functions, 'listDriverApplications',
  )
  const result = await callable()
  if (!Array.isArray(result.data.applications)) throw new Error('Invalid application list')
  return result.data.applications
}

export async function getDriverReview(functions: Functions, driverId: string): Promise<DriverReview> {
  const callable = httpsCallable<{ driverId: string }, DriverReview>(functions, 'getDriverReview')
  const result = await callable({ driverId })
  return result.data
}

export async function getEvidencePreview(functions: Functions, driverId: string, evidenceId: string) {
  const callable = httpsCallable<{ driverId: string; evidenceId: string },
    { contentType: string; base64: string }>(functions, 'getEvidencePreview')
  return (await callable({ driverId, evidenceId })).data
}

export async function approveDriverReview(functions: Functions, scope: 'person' | 'vehicle',
  driverId: string, expectedRevision: number, note: string, capacity?: number, vehicleId?: string) {
  const callable = httpsCallable<Record<string, unknown>, { status: string; revision: number }>(
    functions, scope === 'person' ? 'approveDriverPerson' : 'approveDriverVehicle',
  )
  return (await callable({ driverId, expectedRevision, actionId: crypto.randomUUID(), note,
    ...(scope === 'vehicle' ? { capacity, vehicleId } : {}) })).data
}

async function decision(functions: Functions, name: string, values: Record<string, unknown>) {
  const callable = httpsCallable<Record<string, unknown>, { status?: string; revision: number }>(functions, name)
  return (await callable({ ...values, actionId: crypto.randomUUID() })).data
}

export const requestCorrection = (functions: Functions, driverId: string, evidenceId: string,
  expectedRevision: number, reason: string) => decision(functions, 'requestDriverCorrection',
  { driverId, evidenceId, expectedRevision, reason })

export const rejectReview = (functions: Functions, driverId: string, scope: 'person' | 'vehicle',
  expectedRevision: number, reason: string, vehicleId?: string) => decision(functions, 'rejectDriverReview',
  { driverId, scope, expectedRevision, reason, ...(vehicleId ? { vehicleId } : {}) })

export const reopenApplication = (functions: Functions, driverId: string,
  expectedRevision: number, reason: string) => decision(functions, 'reopenDriverApplication',
  { driverId, expectedRevision, reason })

export const approveRenewal = (functions: Functions, driverId: string, scope: 'photo' | 'licence' | 'rc',
  expectedRevision: number, reason: string, vehicleId?: string) => decision(functions, 'approveDocumentRenewal',
  { driverId, scope, expectedRevision, reason, ...(vehicleId ? { vehicleId } : {}) })
