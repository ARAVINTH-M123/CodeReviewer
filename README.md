# Code Inspector

The project is split into two applications:

- `frontend/` - Next.js web application.
- `backend/` - Spring Boot REST API and PostgreSQL persistence.

## Local setup

1. Create a PostgreSQL database named `codereviewer`.
2. In `backend/`, copy `.env.example` to `.env` and set your database password,
   JWT secret, and initial manager credentials. The backend imports this local
   file when it starts; `.env` is ignored by Git.
3. Start the backend from `backend/`:

   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

4. In a separate terminal, install and start the frontend from `frontend/`:

   ```powershell
   npm install
   npm run dev
   ```

Open `http://localhost:3000/login`. The frontend proxies `/api` requests to the
backend at `http://localhost:8080` by default. Change `BACKEND_URL` when the
backend uses a different local address.

## GitHub App setup (development)

Configure `backend/.env` with the GitHub App values from
`backend/.env.example`, use a fresh webhook secret, and place the private key
at the configured backend resource path. The private key and `.env` are
ignored by Git. In GitHub App settings, set the Setup URL to
`http://localhost:3000/settings/github` and the webhook URL to your Smee
channel. Forward the channel to the backend:

```powershell
npx smee-client --url <your-smee-channel> --path /api/github/webhook
```

In the app, sign in as a manager and open Settings → GitHub to start the
installation. GitHub returns to the setup route, which validates the short-lived
state, verifies the installation through GitHub's API, and synchronizes its
repositories. Production deployments should configure an HTTPS Setup URL and
load the private key from a secret manager or protected external file.

## Checks

Run the frontend checks from `frontend/`:

```powershell
npm run lint
npm run build
```

Run the backend tests from `backend/`:

```powershell
.\mvnw.cmd test
```
