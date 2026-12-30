import { existsSync, readFileSync, writeFileSync } from 'node:fs'
import { resolve } from 'node:path'
import react from '@vitejs/plugin-react'
import { cwd } from 'node:process'
import { defineConfig, loadEnv } from 'vite'

const FIREBASE_SW_ENV_KEYS = [
  'VITE_FIREBASE_API_KEY',
  'VITE_FIREBASE_AUTH_DOMAIN',
  'VITE_FIREBASE_PROJECT_ID',
  'VITE_FIREBASE_STORAGE_BUCKET',
  'VITE_FIREBASE_MESSAGING_SENDER_ID',
  'VITE_FIREBASE_APP_ID',
]

function renderFirebaseServiceWorker(template, env) {
  return FIREBASE_SW_ENV_KEYS.reduce(
    (content, key) => content.replaceAll(`'__${key}__'`, JSON.stringify(env[key]?.trim() || '')),
    template,
  )
}

function firebaseServiceWorkerPlugin(env) {
  let publicSwPath = ''
  let distSwPath = ''
  let isBuild = false

  return {
    name: 'firebase-messaging-sw-env',
    configResolved(config) {
      publicSwPath = resolve(config.publicDir, 'firebase-messaging-sw.js')
      distSwPath = resolve(config.root, config.build.outDir, 'firebase-messaging-sw.js')
      isBuild = config.command === 'build'
    },
    configureServer(server) {
      server.middlewares.use((req, res, next) => {
        const pathname = req.url?.split('?')[0]
        if (pathname !== '/firebase-messaging-sw.js' || !existsSync(publicSwPath)) {
          next()
          return
        }
        const template = readFileSync(publicSwPath, 'utf8')
        res.setHeader('Content-Type', 'application/javascript; charset=utf-8')
        res.setHeader('Cache-Control', 'no-cache')
        res.end(renderFirebaseServiceWorker(template, env))
      })
    },
    closeBundle() {
      if (!isBuild || !existsSync(distSwPath)) return
      const template = readFileSync(distSwPath, 'utf8')
      writeFileSync(distSwPath, renderFirebaseServiceWorker(template, env), 'utf8')
    },
  }
}

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, cwd(), 'VITE_')

  return {
    plugins: [react(), firebaseServiceWorkerPlugin(env)],
    server: {
      proxy: {
        '/api': {
          target: env.VITE_API_PROXY_TARGET?.trim() || 'https://mayday.leafer.dev',
          changeOrigin: true,
        },
      },
    },
  }
})
