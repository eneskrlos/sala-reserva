/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** Base URL del backend. Vacío en dev (se usa el proxy de Vite). */
  readonly VITE_API_BASE_URL?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
