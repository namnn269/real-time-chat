import axios from 'axios'
import { httpClient } from '../../shared/api/httpClient'
import type { ApiResponse, User } from '../../shared/api/types'

export type AuthResponse = {
  accessToken: string
  refreshToken: string
  tokenType: 'Bearer'
  expiresIn: number
  sessionId: number
  user: User
}

export type DeviceSession = {
  id: number
  deviceName: string
  ipAddress?: string
  createdAt: string
  lastUsedAt: string
  expiresAt: string
  active: boolean
}

function deviceName() {
  return `${navigator.platform || 'Web'} browser`
}

export async function login(username: string, password: string) {
  const response = await httpClient.post<ApiResponse<AuthResponse>>('/auth/login', {
    username,
    password,
    deviceName: deviceName(),
  })
  return response.data.data
}

export async function register(username: string, password: string) {
  const response = await httpClient.post<ApiResponse<AuthResponse>>(
    '/auth/register',
    { username, password, deviceName: deviceName() },
  )
  return response.data.data
}

export async function getMe() {
  const response = await httpClient.get<ApiResponse<User>>('/me')
  return response.data.data
}

export async function logout(refreshToken: string) {
  await axios.post(
    `${import.meta.env.VITE_API_URL ?? '/api'}/auth/logout`,
    { refreshToken },
    { timeout: 15_000 },
  )
}

export async function getDeviceSessions() {
  const response =
    await httpClient.get<ApiResponse<DeviceSession[]>>('/auth/sessions')
  return response.data.data
}

export async function revokeDeviceSession(sessionId: number) {
  await httpClient.delete(`/auth/sessions/${sessionId}`)
}
