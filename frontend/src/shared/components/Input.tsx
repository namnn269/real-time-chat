import type { InputHTMLAttributes } from 'react'

export function Input({
  className = '',
  ...props
}: InputHTMLAttributes<HTMLInputElement>) {
  return (
    <input
      className={`w-full rounded-xl border border-black/15 bg-white px-4 py-3 outline-none transition focus:border-teal focus:ring-2 focus:ring-teal/20 ${className}`}
      {...props}
    />
  )
}
