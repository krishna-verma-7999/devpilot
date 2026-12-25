# DevPilot

Chat with your GitHub code. Log in with GitHub, pick a repository, index it, and ask questions about it. Answers are generated from the repository's own code and come with links to the files and lines they were based on.

## Features

- **GitHub login** with OAuth2. Your GitHub token is stored encrypted.
- **Repository sync**: lists your own repositories and those you collaborate on.
- **Indexing in the background**: reads the code files, cuts them into chunks, turns each chunk into an embedding and stores it in pgvector. A progress bar shows how far it has got.
- **Chat with streamed answers**: finds the code chunks closest to your question (RAG) and streams the model's answer word by word over Server-Sent Events.
- **Citations**: every answer links to the files and line ranges it used.
- **Chat history**: separate chat sessions per repository, saved in PostgreSQL.

## Tech stack

| Part | Technologies |
|---|---|
| Backend | Java 21, Spring Boot 4.2, Spring Security (OAuth2 login), Spring Data JPA, Flyway, Spring AI 2.1 |
| AI | OpenAI chat model (`gpt-5.4-mini` by default) and embeddings (`text-embedding-3-small`) |
| Database | PostgreSQL 16 with the pgvector extension |
| Frontend | Next.js 16, React 19, TypeScript, TanStack Query, Tailwind CSS 4, Base UI |

## How it works

```
Browser (Next.js) ──cookie session──> Spring Boot API ──> GitHub API
                                           │                 (repos, file tree, file contents)
                                           ├──> OpenAI       (embeddings, chat answers)
                                           └──> PostgreSQL   (users, repositories, chats,
                                                              vector_store via pgvector)
```

**Indexing** (`POST /api/repos/{id}/index`) replies at once with `202 Accepted`, then a background worker:

1. gets the repository's file tree from GitHub,
2. keeps the code files (skipping folders like `node_modules` and `build`, lock files, hidden files, images, and files over 100 KB),
3. downloads each file and cuts it into chunks of about 200 tokens, labelled with the file path, language and line numbers,
4. turns the chunks into embeddings and saves them in `vector_store`,
5. updates the progress that the frontend polls through `GET /api/repos/{id}/status`.

A diagram of the whole indexing flow is in [`docs/indexing-flow.pdf`](docs/indexing-flow.pdf).

**Chat** (`POST /api/chat/sessions/{id}/messages`):

1. saves the question,
2. finds the 8 most similar chunks of that repository (cosine similarity in pgvector),
3. builds a prompt from those chunks and the question,
4. streams the answer as SSE events: `user_message`, many `token` events, then `assistant_message` (with citations) and `done`.

## Running it locally

### What you need

- Java 21
- Node.js 20.9 or newer
- Docker (for PostgreSQL with pgvector)
- A GitHub OAuth app and an OpenAI API key

### 1. Start the database

```bash
docker compose up -d
```

This starts PostgreSQL with pgvector on port **5433** (database `devpilot`, user and password `postgres`). The backend creates the tables itself with Flyway, and Spring AI creates the `vector_store` table.

### 2. Create a GitHub OAuth app

In GitHub: **Settings → Developer settings → OAuth Apps → New OAuth App**

- Homepage URL: `http://localhost:3000`
- Authorization callback URL: `http://localhost:8080/login/oauth2/code/github`

### 3. Configure the backend

Create `backend/.env` (it is git-ignored):

```properties
GITHUB_CLIENT_ID=your-client-id
GITHUB_CLIENT_SECRET=your-client-secret
OPENAI_API_KEY=your-openai-key
TOKEN_ENCRYPTOR_PASSWORD=a-long-random-secret
```

Optional settings, with their defaults:

| Variable | Default |
|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5433/devpilot` |
| `DB_USERNAME` / `DB_PASSWORD` | `postgres` / `postgres` |
| `FRONTEND_URL` | `http://localhost:3000` |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:3000` |
| `TOKEN_ENCRYPTOR_SALT` | a placeholder: set your own (hex) |
| `OPENAI_CHAT_MODEL` | `gpt-5.4-mini` |
| `OPENAI_EMBEDDING_MODEL` | `text-embedding-3-small` |

Always set your own `TOKEN_ENCRYPTOR_PASSWORD` and `TOKEN_ENCRYPTOR_SALT` outside your own machine: they encrypt the stored GitHub tokens.

### 4. Start the backend

```bash
cd backend
./mvnw spring-boot:run
```

The API runs on `http://localhost:8080`.

### 5. Start the frontend

```bash
cd client
npm install
npm run dev
```

Open `http://localhost:3000`. If the API runs somewhere else, set `NEXT_PUBLIC_API_BASE_URL`.

## API

All `/api/**` endpoints except the login URL need a logged-in session.

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/auth/login-url` | URL that starts the GitHub login |
| GET | `/api/auth/me` | The logged-in user |
| POST | `/api/auth/logout` | Log out |
| GET | `/api/repos?refresh=true` | List repositories (`refresh=true` syncs from GitHub first) |
| GET | `/api/repos/{id}` | One repository |
| POST | `/api/repos/{id}/index` | Start indexing (202) |
| GET | `/api/repos/{id}/status` | Indexing progress |
| POST | `/api/chat/sessions` | Create a chat session |
| GET | `/api/chat/sessions?repositoryId=` | Chat sessions of a repository |
| GET | `/api/chat/sessions/{id}` | Messages of a chat session |
| POST | `/api/chat/sessions/{id}/messages` | Ask a question, answer streamed as SSE |

Errors always come back as `{ "status", "error", "message" }`.

## Project structure

```
backend/                  Spring Boot API
  src/main/java/.../
    config/               security, CORS, encryption, background executor
    controllers/          auth, repositories, chat
    services/             GitHub client, repositories, users, chat
      indexing/           file filter, chunker, indexing job, restart recovery
      ai/                 retrieval, prompts, streaming, citations
    entity/ repository/   JPA entities and Spring Data repositories
  src/main/resources/
    db/migration/         Flyway migrations
client/                   Next.js frontend
  app/                    pages: login, dashboard, chat
  components/ hooks/ lib/
docs/                     diagrams
docker-compose.yml        PostgreSQL with pgvector
```
