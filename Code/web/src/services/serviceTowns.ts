import { httpsCallable, type Functions } from 'firebase/functions'

export interface BoundaryPoint { lat: number; lng: number }
export interface ServiceTown {
  townId: string
  name: string
  version: number
  eRickshawEnabled: boolean
  carpoolEnabled: boolean
  boundary: { vertices: BoundaryPoint[] }
  updatedAt: string | null
}

export async function listStaffServiceTowns(functions: Functions): Promise<ServiceTown[]> {
  const callable = httpsCallable<undefined, { towns: ServiceTown[] }>(functions, 'listStaffServiceTowns')
  const result = await callable()
  if (!Array.isArray(result.data.towns)) throw new Error('Invalid town list')
  return result.data.towns
}

export async function saveServiceTown(functions: Functions, town: Omit<ServiceTown, 'updatedAt' | 'version' | 'townId'> &
  { townId?: string; expectedVersion?: number }, actionId: string): Promise<{ townId: string; version: number }> {
  const callable = httpsCallable<typeof town & { actionId: string }, { townId: string; version: number }>(functions, 'saveServiceTown')
  return (await callable({ ...town, actionId })).data
}
