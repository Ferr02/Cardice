import { existsSync } from 'node:fs'
import { defineConfig } from 'vite'

export default defineConfig({
  define: {
    // Sense google-services.json, registrar el mòbil per a notificacions tanca l'app: només s'activa si hi és.
    __PUSH_ENABLED__: JSON.stringify(existsSync(new URL('./android/app/google-services.json', import.meta.url)))
  }
})
