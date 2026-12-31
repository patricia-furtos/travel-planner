import { createClient } from "@/lib/supabase"

export const backendUrl = (
  process.env.NEXT_PUBLIC_BACKEND_URL ?? "http://localhost:8080"
).replace(/\/+$/, "")

export type Trip = {
  id: string
  name: string
  destination: string | null
  startDate: string | null
  endDate: string | null
  inviteCode: string
  ownerId: string
  ownerName: string | null
  baseCurrency: string
  memberCount: number
  createdAt: string
}

export type TripDetails = Trip & {
  members: Array<{
    id: string
    fullName: string | null
    email: string
  }>
}

export type ItineraryItem = {
  id: string
  title: string
  description: string | null
  location: string | null
  dayDate: string
  startTime: string | null
  category: "FLIGHT" | "ACCOMMODATION" | "ACTIVITY" | "FOOD" | "OTHER"
  completed: boolean
  createdBy: string
  createdAt: string
}

export type LocatedItineraryItem = ItineraryItem & {
  location: string
}

export type ChecklistItem = {
  id: string
  title: string
  completed: boolean
  createdBy: string
  createdByName: string
  assignedToId: string | null
  assignedToName: string | null
  createdAt: string
}

export type CreateTripInput = {
  name: string
  destination: string
  startDate: string | null
  endDate: string | null
  baseCurrency: string
}

export type ExpenseShare = {
  userId: string
  userName: string
  amount: number
}

export type Expense = {
  id: string
  description: string
  amount: number
  currency: string
  baseAmount: number
  exchangeRate: number
  exchangeRateDate: string
  createdAt: string
  paidById: string
  paidByName: string
  shares: ExpenseShare[]
}

export type MemberBalance = {
  userId: string
  userName: string
  paid: number
  owed: number
  balance: number
}

export type Settlement = {
  fromUserId: string
  fromUserName: string
  toUserId: string
  toUserName: string
  amount: number
}

export type Budget = {
  baseCurrency: string
  balances: MemberBalance[]
  expenses: Expense[]
  settlements: Settlement[]
}

export type CreateExpenseInput = {
  description: string
  amount: number
  currency: string
}


export type CreateItineraryItemInput = {
  title: string
  description: string | null
  location: string | null
  dayDate: string
  startTime: string | null
  category: ItineraryItem["category"]
}

export type CreateChecklistItemInput = {
  title: string
  assignedToId?: string | null
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null
}

async function backendRequest<T>(path: string, options: RequestInit = {}): Promise<T> {
  const supabase = createClient()
  const {
    data: { session },
    error: sessionError,
  } = await supabase.auth.getSession()

  if (sessionError) throw sessionError
  if (!session?.access_token) {
    throw new Error("Sesiunea a expirat. Autentifică-te din nou.")
  }

  const headers = new Headers(options.headers)
  headers.set("Authorization", `Bearer ${session.access_token}`)
  if (options.body) headers.set("Content-Type", "application/json")

  const response = await fetch(
    `${backendUrl}${path}`,
    { ...options, headers },
  )
  const responseText = await response.text()
  let payload: unknown
  if (responseText) {
    try {
      payload = JSON.parse(responseText)
    } catch {
      payload = responseText
    }
  }

  if (!response.ok) {
    const message =
      isRecord(payload) && typeof payload.detail === "string"
        ? payload.detail
        : isRecord(payload) && typeof payload.message === "string"
          ? payload.message
          : `Cererea către server a eșuat (${response.status}).`
    throw new Error(message)
  }

  return payload as T
}

export function getTrip(tripId: string) {
  return backendRequest<TripDetails>(`/api/trips/${tripId}`)
}

export function getTrips() {
  return backendRequest<Trip[]>("/api/trips")
}

export function createTrip(input: CreateTripInput) {
  return backendRequest<Trip>("/api/trips", {
    method: "POST",
    body: JSON.stringify(input),
  })
}

export function getTripBudget(tripId: string) {
  return backendRequest<Budget>(`/api/trips/${tripId}/budget`)
}

export function createExpense(tripId: string, input: CreateExpenseInput) {
  return backendRequest<Expense>(`/api/trips/${tripId}/expenses`, {
    method: "POST",
    body: JSON.stringify(input),
  })
}

export function joinTrip(inviteCode: string) {
  return backendRequest<Trip>("/api/trips/join", {
    method: "POST",
    body: JSON.stringify({ inviteCode }),
  })
}

export function getItinerary(tripId: string) {
  return backendRequest<ItineraryItem[]>(`/api/trips/${tripId}/itinerary`)
}

export function createItineraryItem(tripId: string, input: CreateItineraryItemInput) {
  return backendRequest<ItineraryItem>(`/api/trips/${tripId}/itinerary`, {
    method: "POST",
    body: JSON.stringify(input),
  })
}

export function toggleItineraryItem(tripId: string, itemId: string) {
  return backendRequest<ItineraryItem>(`/api/trips/${tripId}/itinerary/${itemId}/toggle`, {
    method: "PATCH",
  })
}

export function deleteItineraryItem(tripId: string, itemId: string) {
  return backendRequest<void>(`/api/trips/${tripId}/itinerary/${itemId}`, {
    method: "DELETE",
  })
}

export function getChecklist(tripId: string) {
  return backendRequest<ChecklistItem[]>(`/api/trips/${tripId}/checklist`)
}

export function createChecklistItem(tripId: string, input: CreateChecklistItemInput) {
  return backendRequest<ChecklistItem>(`/api/trips/${tripId}/checklist`, {
    method: "POST",
    body: JSON.stringify(input),
  })
}

export function toggleChecklistItem(tripId: string, itemId: string) {
  return backendRequest<ChecklistItem>(`/api/trips/${tripId}/checklist/${itemId}/toggle`, {
    method: "PATCH",
  })
}

export function claimChecklistItem(tripId: string, itemId: string) {
  return backendRequest<ChecklistItem>(`/api/trips/${tripId}/checklist/${itemId}/claim`, {
    method: "PATCH",
  })
}

export function deleteChecklistItem(tripId: string, itemId: string) {
  return backendRequest<void>(`/api/trips/${tripId}/checklist/${itemId}`, {
    method: "DELETE",
  })
}
