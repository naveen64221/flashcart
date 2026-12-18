import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// In development, calls to /api/... are forwarded to the Spring Boot backend.
// Example: /api/orders  ->  http://127.0.0.1:8080/orders
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      "/api": {
        target: "http://127.0.0.1:8080",
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/api/, ""),
      },
    },
  },
});
