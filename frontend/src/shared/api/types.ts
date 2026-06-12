export type ApiResponse<T> = {
  data: T
  meta?: unknown
}

export type User = {
  id: number
  username: string
  displayName: string
  avatarUrl?: string
}
