"use client"
import TripBudget from "@/components/trip-budget"
import TripChecklist from "@/components/trip-checklist"
import dynamic from "next/dynamic"
import { useEffect, useMemo, useState } from "react"
import type { FormEvent } from "react"
import Link from "next/link"
import { useRouter } from "next/navigation"
import {
  createItineraryItem,
  deleteItineraryItem,
  getItinerary,
  getTrip,
  toggleItineraryItem,
} from "@/lib/backend-api"
import type {
  CreateItineraryItemInput,
  ItineraryItem,
  LocatedItineraryItem,
  TripDetails,
} from "@/lib/backend-api"
import { createClient } from "@/lib/supabase"

const ItineraryMap = dynamic(() => import("@/components/itinerary-map"), {
  ssr: false,
  loading: () => (
    <div className="mb-5 h-80 animate-pulse rounded-2xl border border-slate-200 bg-slate-100" />
  ),
})

const categories: Array<{ value: ItineraryItem["category"]; label: string }> = [
  { value: "FLIGHT", label: "Zbor" },
  { value: "ACCOMMODATION", label: "Cazare" },
  { value: "ACTIVITY", label: "Activitate" },
  { value: "FOOD", label: "Mâncare" },
  { value: "OTHER", label: "Altele" },
]

const categoryStyles: Record<ItineraryItem["category"], string> = {
  FLIGHT: "bg-sky-100 text-sky-800",
  ACCOMMODATION: "bg-violet-100 text-violet-800",
  ACTIVITY: "bg-emerald-100 text-emerald-800",
  FOOD: "bg-amber-100 text-amber-800",
  OTHER: "bg-slate-100 text-slate-700",
}

type ActiveTab = "itinerary" | "expenses" | "checklist"

function formatDate(value: string) {
  return new Date(`${value}T12:00:00`).toLocaleDateString("ro-RO", {
    day: "numeric",
    month: "long",
    year: "numeric",
  })
}

function formatTripPeriod(trip: TripDetails) {
  if (trip.startDate && trip.endDate) {
    return `${formatDate(trip.startDate)} – ${formatDate(trip.endDate)}`
  }
  if (trip.startDate) return `Începe la ${formatDate(trip.startDate)}`
  if (trip.endDate) return `Se încheie la ${formatDate(trip.endDate)}`
  return "Perioada nu a fost stabilită"
}

function sortItems(items: ItineraryItem[]) {
  return [...items].sort((first, second) =>
    first.dayDate.localeCompare(second.dayDate)
      || (first.startTime ?? "").localeCompare(second.startTime ?? ""),
  )
}

export default function TripDetailsPage({ tripId }: { tripId: string }) {
  const [trip, setTrip] = useState<TripDetails | null>(null)
  const [currentUserId, setCurrentUserId] = useState<string | null>(null)
  const [items, setItems] = useState<ItineraryItem[]>([])
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  const [activeTab, setActiveTab] = useState<ActiveTab>("itinerary")
  const [isAddFormOpen, setIsAddFormOpen] = useState(false)
  const [title, setTitle] = useState("")
  const [dayDate, setDayDate] = useState("")
  const [startTime, setStartTime] = useState("")
  const [category, setCategory] = useState<ItineraryItem["category"]>("ACTIVITY")
  const [location, setLocation] = useState("")
  const [description, setDescription] = useState("")
  const router = useRouter()

  useEffect(() => {
    let cancelled = false

    const loadTrip = async () => {
      try {
        const supabase = createClient()
        const {
          data: { user },
          error: userError,
        } = await supabase.auth.getUser()
        if (userError) throw userError
        if (!user) {
          router.replace("/login")
          return
        }
        setCurrentUserId(user.id)

        const [tripDetails, itinerary] = await Promise.all([
          getTrip(tripId),
          getItinerary(tripId),
        ])
        if (cancelled) return
        setTrip(tripDetails)
        setItems(sortItems(itinerary))
      } catch (loadError) {
        if (!cancelled) {
          setError(loadError instanceof Error ? loadError.message : "Excursia nu a putut fi încărcată.")
        }
      } finally {
        if (!cancelled) setLoading(false)
      }
    }

    void loadTrip()
    return () => {
      cancelled = true
    }
  }, [router, tripId])

  const handleCopyInviteCode = async () => {
    if (!trip) return
    try {
      await navigator.clipboard.writeText(trip.inviteCode)
      setNotice("Codul de invitație a fost copiat.")
      setError(null)
    } catch {
      setError("Codul nu a putut fi copiat. Îl poți selecta și copia manual.")
    }
  }

  const handleAddItem = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setSaving(true)
    setError(null)
    setNotice(null)

    const input: CreateItineraryItemInput = {
      title,
      dayDate,
      startTime: startTime || null,
      category,
      location: location || null,
      description: description || null,
    }

    try {
      const created = await createItineraryItem(tripId, input)
      setItems((currentItems) => sortItems([...currentItems, created]))
      setTitle("")
      setDayDate("")
      setStartTime("")
      setCategory("ACTIVITY")
      setLocation("")
      setDescription("")
      setIsAddFormOpen(false)
      setNotice("Activitatea a fost adăugată.")
    } catch (saveError) {
      setError(saveError instanceof Error ? saveError.message : "Activitatea nu a putut fi adăugată.")
    } finally {
      setSaving(false)
    }
  }

  const handleToggleItem = async (itemId: string) => {
    setError(null)
    try {
      const updated = await toggleItineraryItem(tripId, itemId)
      setItems((currentItems) => currentItems.map((item) => item.id === itemId ? updated : item))
    } catch (toggleError) {
      setError(toggleError instanceof Error ? toggleError.message : "Starea activității nu a putut fi schimbată.")
    }
  }

  const handleDeleteItem = async (itemId: string) => {
    setError(null)
    try {
      await deleteItineraryItem(tripId, itemId)
      setItems((currentItems) => currentItems.filter((item) => item.id !== itemId))
      setNotice("Activitatea a fost ștearsă.")
    } catch (deleteError) {
      setError(deleteError instanceof Error ? deleteError.message : "Activitatea nu a putut fi ștearsă.")
    }
  }

  const itemsByDate = items.reduce<Record<string, ItineraryItem[]>>((grouped, item) => {
    grouped[item.dayDate] ??= []
    grouped[item.dayDate].push(item)
    return grouped
  }, {})
  const dates = Object.keys(itemsByDate).sort()
  const locatedItems = useMemo(
    () => items.filter(
      (item): item is LocatedItineraryItem => Boolean(item.location?.trim()),
    ),
    [items],
  )

  if (loading) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-slate-50">
        <p className="text-slate-500">Se încarcă excursia...</p>
      </div>
    )
  }

  if (!trip) {
    return (
      <main className="min-h-screen bg-slate-50 px-6 py-10">
        <div className="mx-auto max-w-3xl rounded-2xl border border-slate-200 bg-white p-8">
          <p role="alert" className="text-sm text-red-700">
            {error || "Excursia nu este disponibilă."}
          </p>
          <Link href="/" className="mt-5 inline-block text-sm font-medium text-slate-700 hover:text-slate-950">
            Înapoi la excursiile mele
          </Link>
        </div>
      </main>
    )
  }

  return (
    <div className="min-h-screen bg-slate-50">
      <header className="border-b border-slate-200 bg-white px-6 py-4">
        <div className="mx-auto flex max-w-5xl items-center justify-between">
          <Link href="/" className="text-xl font-bold text-slate-900">TravelPlanner</Link>
          <Link href="/" className="text-sm font-medium text-slate-600 hover:text-slate-900">
            ← Excursiile mele
          </Link>
        </div>
      </header>

      <main className="mx-auto max-w-5xl px-6 py-8">
        <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
          <div className="flex flex-col gap-6 sm:flex-row sm:items-start sm:justify-between">
            <div>
              <p className="text-sm font-medium text-slate-500">{trip.destination || "Destinație nespecificată"}</p>
              <h1 className="mt-1 text-3xl font-bold tracking-tight text-slate-900">{trip.name}</h1>
              <p className="mt-2 text-sm text-slate-600">{formatTripPeriod(trip)}</p>
            </div>
            <div className="rounded-xl bg-slate-50 p-4 sm:min-w-56">
              <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Cod de invitație</p>
              <div className="mt-2 flex items-center justify-between gap-3">
                <span className="font-mono text-lg font-bold tracking-wider text-slate-900">{trip.inviteCode}</span>
                <button
                  type="button"
                  onClick={handleCopyInviteCode}
                  className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-100"
                >
                  Copiază
                </button>
              </div>
            </div>
          </div>

          <div className="mt-6 border-t border-slate-100 pt-5">
            <h2 className="text-sm font-semibold text-slate-800">
              Membri ({trip.members.length})
            </h2>
            <ul className="mt-3 flex flex-wrap gap-2">
              {trip.members.map((member) => (
                <li
                  key={member.id}
                  className="rounded-full border border-slate-200 bg-slate-50 px-3 py-1.5 text-sm text-slate-700"
                >
                  {member.fullName || member.email}
                  {member.id === trip.ownerId && (
                    <span className="ml-1 text-xs text-slate-500">(organizator)</span>
                  )}
                </li>
              ))}
            </ul>
          </div>
        </section>

        {(error || notice) && (
          <div className="mt-5 space-y-2">
            {error && (
              <p role="alert" className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">
                {error}
              </p>
            )}
            {notice && (
              <p role="status" className="rounded-lg border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-800">
                {notice}
              </p>
            )}
          </div>
        )}

        <nav aria-label="Secțiunile excursiei" className="mt-8 flex gap-2 border-b border-slate-200">
          {([
            ["itinerary", "Itinerariu"],
            ["expenses", "Cheltuieli"],
            ["checklist", "Checklist"],
          ] as const).map(([tab, label]) => (
            <button
              key={tab}
              type="button"
              onClick={() => setActiveTab(tab)}
              className={`-mb-px border-b-2 px-4 py-3 text-sm font-medium ${
                activeTab === tab
                  ? "border-slate-900 text-slate-900"
                  : "border-transparent text-slate-500 hover:text-slate-800"
              }`}
            >
              {label}
            </button>
          ))}
        </nav>

        {activeTab === "itinerary" ? (
          <section className="py-6">
            <div className="mb-5 flex items-center justify-between gap-4">
              <div>
                <h2 className="text-xl font-bold text-slate-900">Planul pe zile</h2>
                <p className="mt-1 text-sm text-slate-500">Organizează activitățile și momentele importante.</p>
              </div>
              <button
                type="button"
                onClick={() => {
                  setError(null)
                  setIsAddFormOpen(true)
                }}
                className="shrink-0 rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800"
              >
                + Activitate
              </button>
            </div>

            {locatedItems.length > 0 && <ItineraryMap items={locatedItems} />}

            {dates.length === 0 ? (
              <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-10 text-center">
                <p className="font-medium text-slate-700">Itinerariul este gol.</p>
                <p className="mt-1 text-sm text-slate-500">Adaugă prima activitate pentru excursie.</p>
              </div>
            ) : (
              <div className="space-y-5">
                {dates.map((date) => (
                  <section key={date} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
                    <h3 className="border-b border-slate-100 pb-3 text-base font-semibold text-slate-900">
                      {formatDate(date)}
                    </h3>
                    <ul className="divide-y divide-slate-100">
                      {itemsByDate[date].map((item) => (
                        <li key={item.id} className="flex items-start gap-3 py-4 last:pb-1">
                          <input
                            type="checkbox"
                            checked={item.completed}
                            onChange={() => void handleToggleItem(item.id)}
                            aria-label={`Marchează „${item.title}” ca ${item.completed ? "nefinalizată" : "finalizată"}`}
                            className="mt-1 size-4 rounded border-slate-300 accent-slate-900"
                          />
                          <div className="min-w-0 flex-1">
                            <div className="flex flex-wrap items-center gap-2">
                              {item.startTime && (
                                <span className="text-sm font-medium tabular-nums text-slate-500">
                                  {item.startTime.slice(0, 5)}
                                </span>
                              )}
                              <h4 className={`font-semibold ${item.completed ? "text-slate-400 line-through" : "text-slate-900"}`}>
                                {item.title}
                              </h4>
                              <span className={`rounded-full px-2.5 py-1 text-xs font-medium ${categoryStyles[item.category]}`}>
                                {categories.find((option) => option.value === item.category)?.label ?? item.category}
                              </span>
                            </div>
                            {item.location?.trim() && (
                              <p className="mt-1 text-sm text-slate-600">
                                {item.location}
                                <a
                                  href={`https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(item.location)}`}
                                  target="_blank"
                                  rel="noopener noreferrer"
                                  className="ml-2 text-xs font-medium text-sky-700 hover:text-sky-900"
                                >
                                  Vezi pe hartă
                                </a>
                              </p>
                            )}
                            {item.description && <p className="mt-2 whitespace-pre-wrap text-sm text-slate-500">{item.description}</p>}
                          </div>
                          <button
                            type="button"
                            onClick={() => void handleDeleteItem(item.id)}
                            aria-label={`Șterge activitatea „${item.title}”`}
                            className="rounded-lg px-2 py-1 text-sm text-slate-400 hover:bg-red-50 hover:text-red-700"
                          >
                            Șterge
                          </button>
                        </li>
                      ))}
                    </ul>
                  </section>
                ))}
              </div>
            )}
          </section>
        ) : activeTab === "expenses" ? (
          <section className="py-6">
            <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
              <TripBudget tripId={trip.id} baseCurrency={trip.baseCurrency} />
            </div>
          </section>
        ) : (
          <TripChecklist
            tripId={trip.id}
            members={trip.members}
            currentUserId={currentUserId}
          />
        )}
      </main>

      {isAddFormOpen && (
        <div
          className="fixed inset-0 z-[2000] flex items-center justify-center overflow-y-auto bg-slate-950/40 p-4"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget && !saving) setIsAddFormOpen(false)
          }}
        >
          <section
            role="dialog"
            aria-modal="true"
            aria-labelledby="add-activity-title"
            className="my-auto w-full max-w-xl rounded-2xl bg-white p-6 shadow-xl"
          >
            <div className="mb-5 flex items-start justify-between gap-4">
              <div>
                <h2 id="add-activity-title" className="text-xl font-bold text-slate-900">Adaugă o activitate</h2>
                <p className="mt-1 text-sm text-slate-500">Completează detaliile din itinerariu.</p>
              </div>
              <button
                type="button"
                onClick={() => setIsAddFormOpen(false)}
                disabled={saving}
                aria-label="Închide formularul"
                className="rounded-lg px-2 py-1 text-slate-500 hover:bg-slate-100 disabled:opacity-50"
              >
                ✕
              </button>
            </div>

            <form onSubmit={handleAddItem} className="grid gap-4 sm:grid-cols-2">
              {error && (
                <p role="alert" className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700 sm:col-span-2">
                  {error}
                </p>
              )}
              <label className="text-sm font-medium text-slate-700 sm:col-span-2">
                Titlu
                <input
                  required
                  maxLength={160}
                  value={title}
                  onChange={(event) => setTitle(event.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 font-normal"
                  placeholder="ex: Vizită la muzeu"
                />
              </label>
              <label className="text-sm font-medium text-slate-700">
                Data
                <input
                  required
                  type="date"
                  value={dayDate}
                  onChange={(event) => setDayDate(event.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 font-normal"
                />
              </label>
              <label className="text-sm font-medium text-slate-700">
                Ora
                <input
                  type="time"
                  value={startTime}
                  onChange={(event) => setStartTime(event.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 font-normal"
                />
              </label>
              <label className="text-sm font-medium text-slate-700">
                Categoria
                <select
                  value={category}
                  onChange={(event) => setCategory(event.target.value as ItineraryItem["category"])}
                  className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-normal"
                >
                  {categories.map((option) => (
                    <option key={option.value} value={option.value}>{option.label}</option>
                  ))}
                </select>
              </label>
              <label className="text-sm font-medium text-slate-700">
                Locație
                <input
                  maxLength={200}
                  value={location}
                  onChange={(event) => setLocation(event.target.value)}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 font-normal"
                  placeholder="ex: Piața centrală"
                />
              </label>
              <label className="text-sm font-medium text-slate-700 sm:col-span-2">
                Notițe
                <textarea
                  maxLength={2000}
                  rows={3}
                  value={description}
                  onChange={(event) => setDescription(event.target.value)}
                  className="mt-1 w-full resize-y rounded-lg border border-slate-300 px-3 py-2 font-normal"
                  placeholder="Detalii utile pentru grup"
                />
              </label>
              <div className="flex justify-end gap-2 sm:col-span-2">
                <button
                  type="button"
                  onClick={() => setIsAddFormOpen(false)}
                  disabled={saving}
                  className="rounded-lg px-4 py-2 text-sm font-medium text-slate-600 hover:bg-slate-100 disabled:opacity-50"
                >
                  Anulează
                </button>
                <button
                  type="submit"
                  disabled={saving}
                  className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800 disabled:opacity-50"
                >
                  {saving ? "Se adaugă..." : "Adaugă activitatea"}
                </button>
              </div>
            </form>
          </section>
        </div>
      )}
    </div>
  )
}
