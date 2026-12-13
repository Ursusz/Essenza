import fs from 'node:fs';
import path from 'node:path';
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import { VitePWA } from 'vite-plugin-pwa';

// With the mkcert certificate (infra/certs/make-certs.sh) the dev server runs over HTTPS on the LAN,
// so the camera can be tested from a phone without building the nginx image.
const certs = path.resolve(__dirname, '../infra/certs');
const cert = path.join(certs, 'essenza.pem');
const key = path.join(certs, 'essenza-key.pem');
const https = fs.existsSync(cert) && fs.existsSync(key)
  ? { cert: fs.readFileSync(cert), key: fs.readFileSync(key) }
  : undefined;

export default defineConfig({
  plugins: [
    react(),
    VitePWA({ registerType: 'autoUpdate', manifest: false }),
  ],
  server: {
    host: true,
    https,
    proxy: { '/api': 'http://localhost:8080' },
  },
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/test/setup.ts'],
  },
});
