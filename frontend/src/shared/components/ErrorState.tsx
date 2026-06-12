export function ErrorState({ message }: { message: string }) {
  return (
    <div className="m-4 rounded-xl border border-red-300 bg-red-50 p-4 text-sm text-red-700">
      {message}
    </div>
  )
}
