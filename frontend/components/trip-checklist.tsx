"use client"

import { useEffect, useState } from "react"
import type { FormEvent } from "react"
import {
  claimChecklistItem,
  createChecklistItem,
  deleteChecklistItem,
  getChecklist,
  toggleChecklistItem,
} from "@/lib/backend-api"
import type { ChecklistItem, TripDetails } from "@/lib/backend-api"

type ChecklistFilter = "all" | "unassigned" | "mine"

type TripChecklistProps = {
  tripId: string
  members: TripDetails["members"]
  currentUserId: string | null
}

const filters: Array<{ value: ChecklistFilter; label: string }> = [
  { value: "all", label: "Toate" },
  { value: "unassigned", label: "Neasignate" },
  { value: "mine", label: "Ale mele" },
]

export default function TripChecklist({ tripId, members, currentUserId }: TripChecklistProps) {
  const [items, setItems] = useState<ChecklistItem[]>([])
  const [title, setTitle] = useState("")
  const [assignedToId, setAssignedToId] = useState("")
  const [filter, setFilter] = useState<ChecklistFilter>("all")
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [pendingItemIds, setPendingItemIds] = useState<string[]>([])
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)

  useEffect(() => {
    let cancelled = false

    const loadChecklist = async () => {
      try {
        const result = await getChecklist(tripId)
        if (!cancelled) setItems(result)
      } catch (loadError) {
        if (!cancelled) {
          setError(loadError instanceof Error ? loadError.message : "Checklist-ul nu a putut fi încărcat.")
        }
      } finally {
        if (!cancelled) setLoading(false)
      }
    }

    void loadChecklist()
    return () => {
      cancelled = true
    }
  }, [tripId])

  const handleAddItem = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setSaving(true)
    setError(null)
    setNotice(null)

    try {
      const created = await createChecklistItem(tripId, {
        title,
        assignedToId: assignedToId || null,
      })
      setItems((currentItems) => [...currentItems, created])
      setTitle("")
      setAssignedToId("")
      setNotice("Obiectul a fost adăugat în checklist.")
    } catch (saveError) {
      setError(saveError instanceof Error ? saveError.message : "Obiectul nu a putut fi adăugat.")
    } finally {
      setSaving(false)
    }
  }

  const handleToggleItem = async (itemId: string) => {
    setError(null)
    setNotice(null)
    setPendingItemIds((currentIds) => [...currentIds, itemId])

    try {
      const updated = await toggleChecklistItem(tripId, itemId)
      setItems((currentItems) => currentItems.map((item) => item.id === itemId ? updated : item))
    } catch (toggleError) {
      setError(toggleError instanceof Error ? toggleError.message : "Starea obiectului nu a putut fi schimbată.")
    } finally {
      setPendingItemIds((currentIds) => currentIds.filter((id) => id !== itemId))
    }
  }

  const handleDeleteItem = async (itemId: string) => {
    setError(null)
    setNotice(null)
    setPendingItemIds((currentIds) => [...currentIds, itemId])

    try {
      await deleteChecklistItem(tripId, itemId)
      setItems((currentItems) => currentItems.filter((item) => item.id !== itemId))
      setNotice("Obiectul a fost șters din checklist.")
    } catch (deleteError) {
      setError(deleteError instanceof Error ? deleteError.message : "Obiectul nu a putut fi șters.")
    } finally {
      setPendingItemIds((currentIds) => currentIds.filter((id) => id !== itemId))
    }
  }

  const handleClaimItem = async (itemId: string) => {
    setError(null)
    setNotice(null)
    setPendingItemIds((currentIds) => [...currentIds, itemId])

    try {
      const updated = await claimChecklistItem(tripId, itemId)
      setItems((currentItems) => currentItems.map((item) => item.id === itemId ? updated : item))
      setNotice(updated.assignedToId === currentUserId
        ? "Obiectul a fost atribuit ție."
        : "Ai renunțat la responsabilitatea obiectului.")
    } catch (claimError) {
      setError(claimError instanceof Error ? claimError.message : "Responsabilul nu a putut fi actualizat.")
    } finally {
      setPendingItemIds((currentIds) => currentIds.filter((id) => id !== itemId))
    }
  }

  const completedCount = items.filter((item) => item.completed).length
  const progress = items.length ? Math.round((completedCount / items.length) * 100) : 0
  const visibleItems = items.filter((item) => {
    if (filter === "unassigned") return item.assignedToId === null
    if (filter === "mine") return currentUserId !== null && item.assignedToId === currentUserId
    return true
  })

  return (
    <section aria-label="Checklist-ul excursiei" className="py-6">
      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <div>
          <h2 className="text-xl font-bold text-slate-900">Obiecte de împachetat</h2>
          <p className="mt-1 text-sm text-slate-500">Lista este comună tuturor membrilor excursiei.</p>
        </div>

        <div className="mt-5">
          <div className="flex items-center justify-between gap-3 text-sm">
            <span className="font-medium text-slate-700">
              {completedCount} / {items.length} pregătite
            </span>
            <span className="text-slate-500">{progress}%</span>
          </div>
          <div
            role="progressbar"
            aria-label="Progresul checklist-ului"
            aria-valuenow={completedCount}
            aria-valuemin={0}
            aria-valuemax={items.length}
            className="mt-2 h-2 overflow-hidden rounded-full bg-slate-100"
          >
            <div
              className="h-full rounded-full bg-emerald-500 transition-[width]"
              style={{ width: `${progress}%` }}
            />
          </div>
        </div>

        {error && (
          <p role="alert" className="mt-4 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">
            {error}
          </p>
        )}
        {notice && (
          <p role="status" className="mt-4 rounded-lg border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-800">
            {notice}
          </p>
        )}

        <form onSubmit={handleAddItem} className="mt-5 flex flex-col gap-3 sm:flex-row">
          <label className="flex-1 text-sm font-medium text-slate-700">
            Obiect
            <input
              required
              maxLength={255}
              value={title}
              onChange={(event) => setTitle(event.target.value)}
              placeholder="ex: Pașaport"
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 font-normal"
            />
          </label>
          <label className="text-sm font-medium text-slate-700 sm:w-56">
            Cine aduce?
            <select
              value={assignedToId}
              onChange={(event) => setAssignedToId(event.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-normal"
            >
              <option value="">Neasignat</option>
              {members.map((member) => (
                <option key={member.id} value={member.id}>
                  {member.fullName?.trim() || member.email}
                </option>
              ))}
            </select>
          </label>
          <button
            type="submit"
            disabled={saving}
            className="self-end rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800 disabled:opacity-50"
          >
            {saving ? "Se adaugă..." : "Adaugă obiect"}
          </button>
        </form>

        <div className="mt-5 flex flex-wrap gap-2" aria-label="Filtre checklist">
          {filters.map((option) => (
            <button
              key={option.value}
              type="button"
              onClick={() => setFilter(option.value)}
              aria-pressed={filter === option.value}
              className={`rounded-full px-3 py-1.5 text-sm font-medium ${
                filter === option.value
                  ? "bg-slate-900 text-white"
                  : "bg-slate-100 text-slate-600 hover:bg-slate-200"
              }`}
            >
              {option.label}
            </button>
          ))}
        </div>

        <div className="mt-5">
          {loading ? (
            <p className="text-sm text-slate-500">Se încarcă checklist-ul...</p>
          ) : visibleItems.length ? (
            <ul className="divide-y divide-slate-100">
              {visibleItems.map((item) => (
                <li key={item.id} className="flex items-start gap-3 py-3">
                  <input
                    type="checkbox"
                    checked={item.completed}
                    disabled={pendingItemIds.includes(item.id)}
                    onChange={() => void handleToggleItem(item.id)}
                    aria-label={`Marchează „${item.title}” ca ${item.completed ? "neîmpachetat" : "împachetat"}`}
                    className="mt-1 size-4 rounded border-slate-300 accent-slate-900 disabled:opacity-50"
                  />
                  <div className="min-w-0 flex-1">
                    <p className={`text-sm font-medium ${item.completed ? "text-slate-400 line-through" : "text-slate-800"}`}>
                      {item.title}
                    </p>
                    <p className="mt-1 text-xs text-slate-500">Adăugat de {item.createdByName}</p>
                    <span className={`mt-2 inline-flex rounded-full px-2.5 py-1 text-xs font-medium ${
                      item.assignedToId
                        ? "bg-sky-50 text-sky-800"
                        : "bg-slate-100 text-slate-600"
                    }`}>
                      {item.assignedToName ? `Aduce: ${item.assignedToName}` : "Fără responsabil"}
                    </span>
                  </div>
                  <div className="flex shrink-0 flex-col items-end gap-1">
                    <button
                      type="button"
                      disabled={pendingItemIds.includes(item.id) || !currentUserId}
                      onClick={() => void handleClaimItem(item.id)}
                      className="rounded-lg px-2 py-1 text-sm font-medium text-slate-700 hover:bg-slate-100 disabled:opacity-50"
                    >
                      {item.assignedToId === currentUserId ? "Renunță" : "Iau eu"}
                    </button>
                    <button
                      type="button"
                      disabled={pendingItemIds.includes(item.id)}
                      onClick={() => void handleDeleteItem(item.id)}
                      aria-label={`Șterge „${item.title}” din checklist`}
                      className="rounded-lg px-2 py-1 text-sm text-slate-400 hover:bg-red-50 hover:text-red-700 disabled:opacity-50"
                    >
                      Șterge
                    </button>
                  </div>
                </li>
              ))}
            </ul>
          ) : items.length ? (
            <p className="rounded-xl border border-dashed border-slate-300 p-6 text-center text-sm text-slate-500">
              Nu există obiecte care să corespundă filtrului ales.
            </p>
          ) : (
            <p className="rounded-xl border border-dashed border-slate-300 p-6 text-center text-sm text-slate-500">
              Checklist-ul este gol. Adaugă primul obiect de împachetat.
            </p>
          )}
        </div>
      </div>
    </section>
  )
}
