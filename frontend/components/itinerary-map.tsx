"use client"

import { useEffect, useRef, useState } from "react"
import L from "leaflet"
import "leaflet/dist/leaflet.css"
import type { LocatedItineraryItem } from "@/lib/backend-api"

type ItineraryMapProps = {
  items: LocatedItineraryItem[]
}

type Coordinates = [number, number]

const cachePrefix = "travel-planner:nominatim:"
const requestIntervalMs = 1100

const categoryLabels: Record<LocatedItineraryItem["category"], string> = {
  FLIGHT: "Zbor",
  ACCOMMODATION: "Cazare",
  ACTIVITY: "Activitate",
  FOOD: "Mâncare",
  OTHER: "Altele",
}

function normalizedLocation(location: string) {
  return location.trim().toLocaleLowerCase("ro-RO")
}

function cacheKey(location: string) {
  return `${cachePrefix}${encodeURIComponent(normalizedLocation(location))}`
}

function readCachedCoordinates(location: string) {
  const cached = sessionStorage.getItem(cacheKey(location))
  if (cached === null) return { found: false, coordinates: null }

  try {
    const parsed: unknown = JSON.parse(cached)
    if (parsed === null) return { found: true, coordinates: null }
    if (
      Array.isArray(parsed)
      && parsed.length === 2
      && typeof parsed[0] === "number"
      && Number.isFinite(parsed[0])
      && typeof parsed[1] === "number"
      && Number.isFinite(parsed[1])
    ) {
      return { found: true, coordinates: parsed as Coordinates }
    }
  } catch {
    sessionStorage.removeItem(cacheKey(location))
  }

  sessionStorage.removeItem(cacheKey(location))
  return { found: false, coordinates: null }
}

async function findCoordinates(location: string, signal: AbortSignal): Promise<Coordinates | null> {
  const query = new URLSearchParams({
    format: "json",
    limit: "1",
    q: location,
  })
  const response = await fetch(`https://nominatim.openstreetmap.org/search?${query}`, {
    headers: { Accept: "application/json" },
    signal,
  })
  if (!response.ok) {
    throw new Error(`Serviciul de localizare a răspuns cu eroarea ${response.status}.`)
  }

  const results: unknown = await response.json()
  if (!Array.isArray(results)) {
    throw new Error("Răspunsul serviciului de localizare nu este valid.")
  }
  if (results.length === 0) return null

  const firstResult: unknown = results[0]
  if (typeof firstResult !== "object" || firstResult === null) {
    throw new Error("Coordonatele locației nu sunt valide.")
  }
  const latitude = Number("lat" in firstResult ? firstResult.lat : NaN)
  const longitude = Number("lon" in firstResult ? firstResult.lon : NaN)
  if (!Number.isFinite(latitude) || !Number.isFinite(longitude)) {
    throw new Error("Coordonatele locației nu sunt valide.")
  }
  return [latitude, longitude]
}

function createPopup(item: LocatedItineraryItem) {
  const content = document.createElement("div")
  const title = document.createElement("strong")
  title.textContent = item.title
  content.append(title)

  const date = new Intl.DateTimeFormat("ro-RO", {
    day: "numeric",
    month: "long",
    year: "numeric",
  }).format(new Date(`${item.dayDate}T12:00:00`))
  const details = document.createElement("p")
  details.textContent = `${date}${item.startTime ? ` · ${item.startTime.slice(0, 5)}` : ""} · ${categoryLabels[item.category]}`
  content.append(details)

  const mapLink = document.createElement("a")
  mapLink.href = `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(item.location)}`
  mapLink.target = "_blank"
  mapLink.rel = "noopener noreferrer"
  mapLink.textContent = "Deschide în Google Maps"
  content.append(mapLink)
  return content
}

export default function ItineraryMap({ items }: ItineraryMapProps) {
  const containerRef = useRef<HTMLDivElement>(null)
  const mapRef = useRef<L.Map | null>(null)
  const [loading, setLoading] = useState(true)
  const [geocodeError, setGeocodeError] = useState<string | null>(null)
  const [unlocatedCount, setUnlocatedCount] = useState(0)

  useEffect(() => {
    if (!containerRef.current) return

    const map = L.map(containerRef.current).setView([0, 0], 2)
    L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
      maxZoom: 19,
      attribution:
        '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap contributors</a> · geocodare <a href="https://nominatim.openstreetmap.org/">Nominatim</a>',
    }).addTo(map)
    mapRef.current = map

    return () => {
      map.remove()
      mapRef.current = null
    }
  }, [])

  useEffect(() => {
    const map = mapRef.current
    if (!map) return

    let cancelled = false
    const controller = new AbortController()
    const markers: L.CircleMarker[] = []
    setLoading(true)
    setGeocodeError(null)
    setUnlocatedCount(0)

    const loadLocations = async () => {
      const uniqueLocations = [
        ...new Set(items.map((item) => item.location.trim()).filter(Boolean)),
      ]
      const coordinatesByLocation = new Map<string, Coordinates | null>()
      let lastRequestAt = 0
      let requestFailed = false

      for (const location of uniqueLocations) {
        if (cancelled) return
        const key = normalizedLocation(location)
        const cached = readCachedCoordinates(location)
        if (cached.found) {
          coordinatesByLocation.set(key, cached.coordinates)
          continue
        }

        const waitMs = requestIntervalMs - (Date.now() - lastRequestAt)
        if (lastRequestAt > 0 && waitMs > 0) {
          await new Promise((resolve) => window.setTimeout(resolve, waitMs))
        }
        if (cancelled) return

        lastRequestAt = Date.now()
        try {
          const coordinates = await findCoordinates(location, controller.signal)
          coordinatesByLocation.set(key, coordinates)
          sessionStorage.setItem(cacheKey(location), JSON.stringify(coordinates))
        } catch (error) {
          if (cancelled) return
          setGeocodeError(
            error instanceof Error
              ? `Locațiile nu au putut fi căutate pe hartă: ${error.message}`
              : "Locațiile nu au putut fi căutate pe hartă.",
          )
          requestFailed = true
          break
        }
      }

      if (cancelled) return

      let unlocatedCount = 0
      for (const item of items) {
        const coordinates = coordinatesByLocation.get(normalizedLocation(item.location))
        if (!coordinates) {
          unlocatedCount += 1
          continue
        }
        markers.push(L.circleMarker(coordinates, {
          radius: 8,
          color: "#ffffff",
          weight: 2,
          fillColor: "#0f172a",
          fillOpacity: 0.95,
        }).addTo(map).bindPopup(createPopup(item)))
      }

      if (markers.length > 0) {
        map.fitBounds(L.featureGroup(markers).getBounds(), {
          padding: [24, 24],
          maxZoom: 14,
        })
      }
      setUnlocatedCount(unlocatedCount)
      if (requestFailed && markers.length === 0) {
        setUnlocatedCount(items.length)
      }
      setLoading(false)
    }

    void loadLocations()
    return () => {
      cancelled = true
      controller.abort()
      markers.forEach((marker) => marker.remove())
    }
  }, [items])

  return (
    <section aria-label="Harta itinerariului" className="relative z-0 isolate mb-5 overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">
      <div className="border-b border-slate-100 px-5 py-3">
        <h3 className="font-semibold text-slate-900">Harta activităților</h3>
        {loading ? (
          <p role="status" className="mt-1 text-sm text-slate-500">Se caută locațiile pe hartă...</p>
        ) : geocodeError ? (
          <p role="alert" className="mt-1 text-sm text-red-700">{geocodeError}</p>
        ) : unlocatedCount > 0 ? (
          <p role="status" className="mt-1 text-sm text-slate-500">
            Nu am găsit coordonatele pentru {unlocatedCount} {unlocatedCount === 1 ? "activitate" : "activități"}.
          </p>
        ) : null}
      </div>
      <div ref={containerRef} className="h-80 w-full" />
    </section>
  )
}
