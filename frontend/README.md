# OakCraft ERP — Furniture Shop Management System (Frontend)

Enterprise React + TypeScript frontend for managing furniture retail branches, users, catalog products, branch inventory, customers, sales orders/billing, and operational reports, designed to integrate directly with an existing **Java 21 / Spring Boot / Spring Security / MySQL** REST backend.

## Tech Stack

- React 19 + TypeScript + Vite
- Tailwind CSS v4
- Axios (session cookie `withCredentials: true` + `XSRF-TOKEN` CSRF support)
- React Router v6 (role-based protected routes)
- Lucide React Icons
- Recharts

## Setup & Run Locally

1. **Install dependencies**
   ```bash
   npm install
   ```

2. **Configure environment variables**
   ```bash
   cp .env.example .env
   ```
   Default `.env`:
   ```env
   VITE_API_BASE_URL=http://localhost:8080
   VITE_API_PREFIX=/api
   VITE_AUTH_MODE=json
   ```
   - Set `VITE_AUTH_MODE=form` if your Spring Security uses default `http.formLogin()` (`/login`) instead of a JSON controller (`/api/auth/login`).

3. **Start the development server**
   ```bash
   npm run dev
   ```

4. **Type-check & production build**
   ```bash
   npm run lint
   npm run build
   ```

## Spring Boot Backend Integration Guide

### 1. CORS Configuration
Ensure your Spring Boot `SecurityFilterChain` / `CorsConfigurationSource` allows your frontend origin with credentials enabled:
- `allowCredentials`: `true`
- `allowedMethods`: `["GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"]`
- `allowedHeaders`: `["*"]` (or explicitly include `Content-Type`, `X-XSRF-TOKEN`)

### 2. Spring Security Session & CSRF
`src/services/apiClient.ts` configures:
- `withCredentials: true` so `JSESSIONID` session cookies are automatically included.
- Automatic reading of the `XSRF-TOKEN` cookie and attachment of the `X-XSRF-TOKEN` header on `POST`, `PUT`, `PATCH`, and `DELETE` requests (compatible with `CookieCsrfTokenRepository.withHttpOnlyFalse()`).
- Normalized HTTP error handling for `400`, `401`, `403`, `404`, `409`, and `500` responses in `src/utils/errorUtils.ts`.

### 3. Services Mapped to Spring Boot Endpoints (`src/config/endpoints.ts`)
- `src/services/authService.ts` -> `/api/auth/login` (or `/login`), `/api/auth/me`, `/api/auth/logout`
- `src/services/dashboardService.ts` -> `/api/dashboard/summary`
- `src/services/branchService.ts` -> `/api/branches`
- `src/services/userService.ts` -> `/api/users`
- `src/services/productService.ts` -> `/api/products`
- `src/services/inventoryService.ts` -> `/api/inventory`, `/api/inventory/adjust`, `/api/inventory/transactions`
- `src/services/customerService.ts` -> `/api/customers`, `/api/customers/{id}/purchases`
- `src/services/salesService.ts` -> `/api/sales`
- `src/services/reportService.ts` -> `/api/reports/sales/daily`, `/api/reports/sales/monthly`, `/api/reports/sales/by-branch`, `/api/reports/inventory`

### 4. Role-Based Access Controls
- `ADMIN` — All modules (Dashboard, Branches, Users, Products, Inventory, Customers, Sales & Billing, Reports)
- `BRANCH_MANAGER` — Dashboard, Products, Inventory, Customers, Sales & Billing, Reports
- `STAFF` — Dashboard, Products (view), Inventory (view), Customers, Sales & Billing

> Backend Spring Security (`@PreAuthorize` / request matchers) remains the authoritative security boundary.

### 5. Temporary UI Preview Mode
On the Login page, a clearly labeled **UI Preview Mode (Temporary Mock Data)** option lets you explore every screen using in-memory mock data (`src/services/mockData.ts`) before connecting your live Spring Boot endpoints. A persistent warning banner is displayed whenever Preview Mode is active.
