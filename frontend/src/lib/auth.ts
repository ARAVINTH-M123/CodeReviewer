"use client";

import { create } from "zustand";
import { api, clearToken, getToken, setToken } from "./api";
import type { LoginResponse, UserDto } from "./types";

interface AuthState {
  token: string | null;
  user: UserDto | null;
  loading: boolean;
  login: (email: string, password: string) => Promise<LoginResponse>;
  logout: () => void;
  refreshUser: () => Promise<void>;
  updateUser: (user: UserDto) => void;
}

export const useAuth = create<AuthState>((set) => ({
  token: typeof window === "undefined" ? null : getToken(),
  user: null,
  loading: typeof window !== "undefined" && !!getToken(),

  login: async (email: string, password: string) => {
    const response = await api.post<LoginResponse>("/api/auth/login", {
      email,
      password,
    });
    setToken(response.token);
    set({ token: response.token, user: response.user, loading: false });
    return response;
  },

  logout: () => {
    api.post("/api/auth/logout").catch(() => undefined);
    clearToken();
    set({ token: null, user: null, loading: false });
  },

  refreshUser: async () => {
    if (!getToken()) {
      set({ token: null, user: null, loading: false });
      return;
    }
    try {
      const user = await api.get<UserDto>("/api/auth/me");
      set({ user, token: getToken(), loading: false });
    } catch {
      set({ token: null, user: null, loading: false });
    }
  },

  updateUser: (user: UserDto) => set({ user }),
}));

export function isManager(user: UserDto | null): boolean {
  return user?.role === "MANAGER";
}
