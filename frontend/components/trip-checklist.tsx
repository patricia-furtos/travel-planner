"use client"

import { useEffect, useState } from "react"
import type { FormEvent } from "react"
import {
  createChecklistItem,
  deleteChecklistItem,
  getChecklist,
  toggleChecklistItem,
} from "@/lib/backend-api"
import type { ChecklistItem } from "@/lib/backend-api"

export default function TripChecklist({ tripId }: { tripId: string }) {
  const [items, setItems] = useState<ChecklistItem[]>([])
  const [title, setTitle] = useState("")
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
      const created = await createChecklistItem(tripId, { title })
      setItems((currentItems) => [...currentItems, created])
      setTitle("")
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

  return (
    <section aria-label="Checklist-ul excursiei" className="py-6">
      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <div>
          <h2 className="text-xl font-bold text-slate-900">Obiecte de împachetat</h2>
          <p className="mt-1 text-sm text-slate-500">Lista este comună tuturor membrilor excursiei.</p>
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
          <button
            type="submit"
            disabled={saving}
            className="self-end rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800 disabled:opacity-50"
          >
            {saving ? "Se adaugă..." : "Adaugă obiect"}
          </button>
        </form>

        <div className="mt-5">
          {loading ? (
            <p className="text-sm text-slate-500">Se încarcă checklist-ul...</p>
          ) : items.length ? (
            <ul className="divide-y divide-slate-100">
              {items.map((item) => (
                <li key={item.id} className="flex items-center gap-3 py-3">
                  <input
                    type="checkbox"
                    checked={item.completed}
                    disabled={pendingItemIds.includes(item.id)}
                    onChange={() => void handleToggleItem(item.id)}
                    aria-label={`Marchează „${item.title}” ca ${item.completed ? "neîmpachetat" : "împachetat"}`}
                    className="size-4 rounded border-slate-300 accent-slate-900 disabled:opacity-50"
                  />
                  <span className={`min-w-0 flex-1 text-sm ${item.completed ? "text-slate-400 line-through" : "text-slate-800"}`}>
                    {item.title}
                  </span>
                  <button
                    type="button"
                    disabled={pendingItemIds.includes(item.id)}
                    onClick={() => void handleDeleteItem(item.id)}
                    aria-label={`Șterge „${item.title}” din checklist`}
                    className="rounded-lg px-2 py-1 text-sm text-slate-400 hover:bg-red-50 hover:text-red-700 disabled:opacity-50"
                  >
                    Șterge
                  </button>
                </li>
              ))}
            </ul>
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
