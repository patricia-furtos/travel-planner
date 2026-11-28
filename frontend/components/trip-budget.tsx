"use client"

import { useEffect, useState } from "react"
import type { FormEvent } from "react"
import {
  createExpense,
  getTripBudget,
  type Budget,
} from "@/lib/backend-api"

type TripBudgetProps = {
  tripId: string
  baseCurrency: string
}

function formatMoney(amount: number, currency: string) {
  return new Intl.NumberFormat("ro-RO", {
    style: "currency",
    currency,
  }).format(amount)
}

export default function TripBudget({ tripId, baseCurrency }: TripBudgetProps) {
  const [budget, setBudget] = useState<Budget | null>(null)
  const [description, setDescription] = useState("")
  const [amount, setAmount] = useState("")
  const [currency, setCurrency] = useState(baseCurrency)
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    let cancelled = false

    const loadBudget = async () => {
      try {
        const result = await getTripBudget(tripId)
        if (!cancelled) setBudget(result)
      } catch (err) {
        if (!cancelled) {
          setError(err instanceof Error ? err.message : "Bugetul nu a putut fi încărcat.")
        }
      } finally {
        if (!cancelled) setLoading(false)
      }
    }

    void loadBudget()
    return () => {
      cancelled = true
    }
  }, [tripId])

  const handleAddExpense = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError(null)
    setSaving(true)

    try {
      await createExpense(tripId, {
        description,
        amount: Number(amount),
        currency,
      })
      setDescription("")
      setAmount("")
      try {
        setBudget(await getTripBudget(tripId))
      } catch (err) {
        setError(
          err instanceof Error
            ? `Cheltuiala a fost salvată, dar bugetul nu s-a putut actualiza: ${err.message}`
            : "Cheltuiala a fost salvată, dar bugetul nu s-a putut actualiza.",
        )
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : "Cheltuiala nu a putut fi adăugată.")
    } finally {
      setSaving(false)
    }
  }

  if (loading) {
    return <p className="mt-4 text-sm text-slate-500">Se încarcă bugetul...</p>
  }

  return (
    <section aria-label="Bugetul excursiei" className="mt-5 border-t border-slate-100 pt-4">
      <h4 className="font-semibold text-slate-900">
        Buget comun · {budget?.baseCurrency ?? baseCurrency}
      </h4>

      {error && (
        <p role="alert" className="mt-3 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">
          {error}
        </p>
      )}

      <form onSubmit={handleAddExpense} className="mt-4 grid gap-3 sm:grid-cols-2">
        <label className="text-sm font-medium text-slate-700 sm:col-span-2">
          Descriere
          <input
            required
            maxLength={120}
            value={description}
            onChange={(event) => setDescription(event.target.value)}
            placeholder="ex: Cină în oraș"
            className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 font-normal"
          />
        </label>
        <label className="text-sm font-medium text-slate-700">
          Sumă
          <input
            required
            type="number"
            min="0.01"
            step="any"
            value={amount}
            onChange={(event) => setAmount(event.target.value)}
            placeholder="0,00"
            className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 font-normal"
          />
        </label>
        <label className="text-sm font-medium text-slate-700">
          Monedă plătită
          <select
            value={currency}
            onChange={(event) => setCurrency(event.target.value)}
            className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-normal"
          >
            <option value="EUR">EUR — Euro</option>
            <option value="USD">USD — Dolar american</option>
            <option value="GBP">GBP — Liră sterlină</option>
            <option value="RON">RON — Leu românesc</option>
            <option value="JPY">JPY — Yen japonez</option>
            <option value="CHF">CHF — Franc elvețian</option>
            <option value="CAD">CAD — Dolar canadian</option>
          </select>
        </label>
        <button
          type="submit"
          disabled={saving}
          className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800 disabled:opacity-50 sm:col-span-2"
        >
          {saving ? "Se adaugă..." : "Adaugă cheltuiala"}
        </button>
      </form>

      <div className="mt-5">
        <h5 className="text-sm font-semibold text-slate-800">Solduri</h5>
        {budget?.balances.length ? (
          <ul className="mt-2 divide-y divide-slate-100">
            {budget.balances.map((member) => (
              <li key={member.userId} className="flex items-center justify-between gap-3 py-2 text-sm">
                <span className="text-slate-700">{member.userName}</span>
                <span className={member.balance >= 0 ? "font-medium text-emerald-700" : "font-medium text-rose-700"}>
                  {member.balance > 0 ? "+" : ""}
                  {formatMoney(member.balance, budget.baseCurrency)}
                </span>
              </li>
            ))}
          </ul>
        ) : (
          <p className="mt-2 text-sm text-slate-500">Nu există membri în această excursie.</p>
        )}
      </div>

      <div className="mt-5">
        <h5 className="text-sm font-semibold text-slate-800">Decontare simplificată</h5>
        {budget?.settlements.length ? (
          <ul className="mt-2 space-y-2">
            {budget.settlements.map((settlement, index) => (
              <li key={`${settlement.fromUserId}-${settlement.toUserId}-${index}`} className="rounded-lg bg-amber-50 px-3 py-2 text-sm text-amber-950">
                {settlement.fromUserName} îi datorează lui {settlement.toUserName}{" "}
                <strong>{formatMoney(settlement.amount, budget.baseCurrency)}</strong>
              </li>
            ))}
          </ul>
        ) : (
          <p className="mt-2 text-sm text-slate-500">Toate cheltuielile sunt decontate.</p>
        )}
      </div>

      <div className="mt-5">
        <h5 className="text-sm font-semibold text-slate-800">Cheltuieli recente</h5>
        {budget?.expenses.length ? (
          <ul className="mt-2 divide-y divide-slate-100">
            {budget.expenses.map((expense) => (
              <li key={expense.id} className="py-3">
                <div className="flex items-start justify-between gap-3 text-sm">
                  <div>
                    <p className="font-medium text-slate-900">{expense.description}</p>
                    <p className="mt-1 text-slate-500">
                      Plătit de {expense.paidByName} · {formatMoney(expense.amount, expense.currency)}
                    </p>
                  </div>
                  <p className="shrink-0 font-semibold text-slate-900">
                    {formatMoney(expense.baseAmount, budget.baseCurrency)}
                  </p>
                </div>
                {expense.currency !== budget.baseCurrency && (
                  <p className="mt-1 text-xs text-slate-500">
                    Curs {expense.exchangeRate} din {expense.exchangeRateDate}
                  </p>
                )}
              </li>
            ))}
          </ul>
        ) : (
          <p className="mt-2 text-sm text-slate-500">Nu au fost adăugate cheltuieli.</p>
        )}
      </div>
    </section>
  )
}
