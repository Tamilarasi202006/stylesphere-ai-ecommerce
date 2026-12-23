# StyleSphere AI — Fashion E-Commerce Platform

A full-stack, AI-assisted fashion e-commerce platform combining a **Spring Boot 4** REST API, a **FastAPI** rule-based AI recommendation microservice, a **React + TypeScript + Tailwind CSS** storefront/admin dashboard, and **MySQL 8**.

---

## Key Features

- **Authentication & RBAC:** JWT stateless auth, BCrypt password hashing, `CUSTOMER` and `ADMIN` roles.
- **Catalog & Discovery:** Categories, products with `BigDecimal` pricing & discounts, search, multi-filter (`q`, `categoryId`, `minPrice`, `maxPrice`, `color`, `productSize`, `brand`), pagination (max 50), and 7 sort options including `rating_desc`.
- **Shopping Flow:** Wishlist (`move-to-cart`), cart with stock checks (`1..10`), checkout with coupons (`PERCENTAGE` / `FIXED`, caps, min order, expiry, usage limits with row locking), transactional orders (`PESSIMISTIC_WRITE`), simulated payment gateway (success / failure / retry / refund), cancellation with stock & coupon restoration.
- **Reviews & Ratings:** Verified-purchase reviews (`DELIVERED` orders only), duplicate prevention, owner-only edit/delete, average rating summary.
- **Order Tracking:** Transactional audit trail (`order_status_history`) with vertical timeline UI.
- **Profile Management:** Self-service display name update and BCrypt password change.
- **Secure Image Upload:** Admin-only upload with MIME + magic-byte validation (JPEG/PNG/WebP, max 5 MB), UUID filenames, path-traversal protection, `X-Content-Type-Options: nosniff`, and orphan-file rollback cleanup.
- **Admin Dashboard:** Tabbed dashboard with revenue/order/customer/product KPIs, monthly revenue chart, top products & categories, product/inventory CRUD + image upload, category CRUD, order status management, and read-only user directory.
- **AI Fashion Studio (FastAPI, Read-Only MySQL):**
  - Outfit Recommendations (`POST /recommend/outfit`)
  - Occasion Planner (`POST /recommend/occasion`)
  - Budget Bundle Planner (`POST /recommend/budget`)
  - Brand Alternatives (`POST /recommend/alternatives`)
  - Smart Natural Language Search (`POST /recommend/search`)
  - Rule-Based Fashion Assistant Chat (`POST /assistant/chat`)
  - Spring Boot gateway proxy at `/api/ai/**` with `503` graceful downtime handling.

---

## Architecture

```mermaid
flowchart LR
    U[Browser / User] --> F["React + TypeScript (Vite / Nginx)<br/>:5173"]
    F -->|REST + Bearer JWT| B["Spring Boot 4.1.3 (Java 21)<br/>:8080"]
    B -->|JPA Read/Write| M[("MySQL 8.0<br/>stylesphere_ai")]
    B -->|"/api/ai/** proxy"| A["FastAPI AI Service (Python 3.12)<br/>:8000"]
    A -->|Read-only SQLAlchemy| M
```

---

## Tech Stack

| Layer | Technologies |
|---|---|
| **Frontend** | React 18, TypeScript, Vite 6, Tailwind CSS 3, React Router 6, Axios |
| **Backend** | Java 21, Spring Boot 4.1.3, Spring Security (JWT), Spring Data JPA, Lombok, Maven |
| **AI Service** | Python 3.12, FastAPI, SQLAlchemy, PyMySQL, Pydantic v2, Uvicorn, Pytest |
| **Database** | MySQL 8.0 (`ddl-auto=validate`) |
| **Deployment** | Docker, Docker Compose, Nginx |

---

## Repository Structure

```text
StyleSphere/
├── stylesphere/        # Spring Boot backend (Java 21 / Maven)
├── frontend/           # React + TypeScript + Tailwind SPA (Vite / Nginx)
├── ai-service/         # FastAPI AI recommendation service (Python)
├── docker-compose.yml  # Full-stack container orchestration
├── .env.example        # Environment variable template (no real secrets)
└── README.md
```

---

## Running Locally (Development)

### Prerequisites
- JDK **21** (Lombok requires JDK 21)
- Node.js **20+**
- Python **3.10+**
- MySQL **8.0** with database `stylesphere_ai`

### 1. FastAPI AI Service
```powershell
cd ai-service
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt

$env:DB_HOST="localhost"
$env:DB_USER="stylesphere"
$env:DB_PASSWORD="your-password"
$env:DB_NAME="stylesphere_ai"

pytest -v
uvicorn app.main:app --reload --port 8000
```
Interactive OpenAPI/Swagger UI: **http://localhost:8000/docs**

### 2. Spring Boot Backend
```powershell
cd stylesphere
java -version   # confirm 21

$env:DB_PASSWORD="your-password"
$env:JWT_SECRET="your-random-secret-at-least-32-characters-long"

.\mvnw.cmd clean test
.\mvnw.cmd spring-boot:run
```

### 3. React Frontend
```powershell
cd frontend
npm install
npm run dev
```
Open **http://localhost:5173**

---

## Docker Production Deployment

1. Copy `.env.example` to `.env` and replace all placeholder values:
   ```powershell
   copy .env.example .env
   ```
2. Build and start all services:
   ```powershell
   docker compose up --build -d
   ```
3. Access the services:
   - Frontend: **http://localhost:5173**
   - Spring Boot API: **http://localhost:8080**
   - FastAPI Swagger UI: **http://localhost:8000/docs**
4. Stop containers:
   ```powershell
   docker compose down
   ```

> **Note:** Spring Boot uses `spring.jpa.hibernate.ddl-auto=validate`. Ensure your MySQL schema tables (`users`, `categories`, `products`, `cart_items`, `wishlist_items`, `orders`, `order_items`, `payments`, `reviews`, `coupons`, `order_status_history`) are initialized before starting the backend against a fresh volume.

---

## Core API Endpoints

### Auth & Profile
- `POST /api/auth/register` — Register customer account
- `POST /api/auth/login` — Login and receive JWT
- `GET /api/profile` — Get current user profile
- `PUT /api/profile` — Update display name
- `PUT /api/profile/password` — Change password (`204`)

### Catalog & Reviews
- `GET /api/categories` — List categories (`POST/PUT/DELETE` Admin only)
- `GET /api/products` — Search, filter, sort, paginate products (`POST/PUT/DELETE` Admin only)
- `GET /api/products/{id}` — Product details
- `POST /api/admin/products/{productId}/image` — Upload product image (Admin)
- `GET /api/products/{productId}/reviews` — Public paged reviews & average rating
- `POST /api/products/{productId}/reviews` — Add verified-purchase review
- `PUT/DELETE /api/reviews/{reviewId}` — Edit/delete own review

### Shopping & Orders
- `GET/POST/PUT/DELETE /api/cart/**` — Cart management
- `GET/POST/DELETE /api/wishlist/**` — Wishlist & `move-to-cart`
- `POST /api/coupons/validate` — Server-side cart coupon preview
- `POST /api/orders`, `GET /api/orders`, `GET /api/orders/{id}`, `POST /api/orders/{id}/cancel`
- `GET /api/orders/{id}/tracking` — Order status timeline
- `POST /api/orders/{orderId}/pay`, `GET /api/orders/{orderId}/payment`

### Admin
- `GET /api/admin/orders`, `PUT /api/admin/orders/{id}/status`
- `POST/GET/PUT /api/admin/coupons`, `PATCH /api/admin/coupons/{id}/active`
- `GET /api/admin/users`
- `GET /api/admin/analytics/summary`, `/revenue/monthly`, `/products/top`, `/categories/top`, `/orders/status-summary`

### AI Stylist (via Spring Boot Gateway or FastAPI `/docs`)
- `POST /api/ai/recommend/outfit`
- `POST /api/ai/recommend/occasion`
- `POST /api/ai/recommend/budget`
- `POST /api/ai/recommend/alternatives`
- `POST /api/ai/recommend/search`
- `POST /api/ai/assistant/chat`

---

## Screenshots

*(Add screenshots to a `docs/screenshots/` folder and link them here:)*
- Home & Search Catalog (`docs/screenshots/home.png`)
- Product Details & AI Recommendations (`docs/screenshots/product-details.png`)
- AI Fashion Studio Chat (`docs/screenshots/ai-studio.png`)
- Checkout & Order Tracking (`docs/screenshots/order-tracking.png`)
- Admin Analytics Dashboard (`docs/screenshots/admin-dashboard.png`)

---

## Future Enhancements

- Plug in an LLM provider (Gemini / OpenAI) behind `assistant_service.py` while keeping the same API contract.
- Swap `LocalStorageService` for AWS S3 or Cloudinary.
- Swap `SimulatedPaymentGateway` for Razorpay / Stripe live checkout.
- Add Flyway database migrations for automated fresh-environment schema setup.
- Add CI/CD pipeline (GitHub Actions running `mvnw test`, `pytest`, and `npm run build`).
