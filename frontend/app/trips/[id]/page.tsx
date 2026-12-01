import { Suspense } from "react"
import TripDetailsPage from "./trip-details-page"

export default function Page({
  params,
}: {
  params: Promise<{ id: string }>
}) {
  return (
    <Suspense
      fallback={
        <div className="flex min-h-screen items-center justify-center bg-slate-50">
          <p className="text-slate-500">Se încarcă excursia...</p>
        </div>
      }
    >
      {params.then(({ id }) => <TripDetailsPage tripId={id} />)}
    </Suspense>
  )
}
