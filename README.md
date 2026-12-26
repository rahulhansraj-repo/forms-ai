<p align="center">
  <img src="assets/banner.svg" alt="Forms AI" width="100%">
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Backend-Spring_Boot_3.5-6DB33F?style=for-the-badge&logo=springboot&logoColor=white" alt="Backend: Spring Boot 3.5">
  <img src="https://img.shields.io/badge/Language-Java_17-F97316?style=for-the-badge&logo=openjdk&logoColor=white" alt="Language: Java 17">
  <img src="https://img.shields.io/badge/Frontend-React_19-00B4D8?style=for-the-badge&logo=react&logoColor=white" alt="Frontend: React 19">
  <img src="https://img.shields.io/badge/Database-PostgreSQL-3B82F6?style=for-the-badge&logo=postgresql&logoColor=white" alt="Database: PostgreSQL">
</p>

<p align="center">
  <b>Describe a form, refine it in chat, publish it to Google Forms.</b><br>
  A full-stack app that turns plain sentences into real Google Forms and Google Sheets updates.
</p>

<p align="center">
  <a href="#see-it-work">Preview</a> &nbsp;•&nbsp;
  <a href="#what-you-can-ask">What you can ask</a> &nbsp;•&nbsp;
  <a href="#how-it-works">How it works</a> &nbsp;•&nbsp;
  <a href="#project-structure">Project structure</a> &nbsp;•&nbsp;
  <a href="#run-it">Run it</a>
</p>

---

## See it work

<p align="center">
  <img src="assets/form-editor.png" alt="A chat message becomes an editable form draft" width="760">
</p>

<p align="center">
  <img src="assets/google-sheets.png" alt="Reading a linked Google Sheet and preparing a change" width="760">
</p>

## From manual steps to one sentence

Building a form usually means adding every question by hand, choosing each answer type, and starting over when the plan changes.

| | By hand | With this app |
|---|---|---|
| **Create a form** | Add each question yourself | Describe it in one sentence |
| **Change it** | Find the question and edit it | Ask in chat, or edit the live draft |
| **Go back** | Remember what it looked like | Restore any earlier version |
| **Update a sheet** | Search for the row, then the cell | "Change STU001's Department to CSE" |

## What you can ask

| Area | Example | What happens |
|---|---|---|
| ![Forms](https://img.shields.io/badge/Google_Forms-7248B9?style=flat-square&logo=googleforms&logoColor=white) | "Create a college hackathon registration form" | A draft with sections and questions |
| ![Forms](https://img.shields.io/badge/Google_Forms-7248B9?style=flat-square&logo=googleforms&logoColor=white) | "Add a linear scale question about coding experience" | A new version of the draft |
| ![Forms](https://img.shields.io/badge/Google_Forms-7248B9?style=flat-square&logo=googleforms&logoColor=white) | "What else can I ask?" | Ideas for more questions |
| ![Sheets](https://img.shields.io/badge/Google_Sheets-34A853?style=flat-square&logo=googlesheets&logoColor=white) | Paste a spreadsheet link | The sheet is linked to the chat |
| ![Sheets](https://img.shields.io/badge/Google_Sheets-34A853?style=flat-square&logo=googlesheets&logoColor=white) | "Show me the first 5 rows" | The rows appear as a table |
| ![Sheets](https://img.shields.io/badge/Google_Sheets-34A853?style=flat-square&logo=googlesheets&logoColor=white) | "Change STU001's Department to CSE" | The change is prepared, and runs when you click |

## How it works

```mermaid
flowchart LR
    A([Chat message]) --> B[Detect<br/>the intent]
    B --> C[Pick the<br/>right handler]
    C --> D[Check the<br/>AI output]
    D --> E[Save a new<br/>draft version]
    E --> F([Create<br/>Google Form])
    D -. invalid .-> U[[Draft stays<br/>unchanged]]
    F -. fails .-> R[[Retry without<br/>a duplicate]]

    classDef start fill:#0E7490,stroke:#22D3EE,color:#fff
    classDef step fill:#3730A3,stroke:#818CF8,color:#fff
    classDef finish fill:#7E22CE,stroke:#D8B4FE,color:#fff
    classDef undo fill:#7F1D1D,stroke:#FCA5A5,color:#fff
    class A start
    class B,C,D,E step
    class F finish
    class U,R undo
```

**The key idea is that the AI only edits a draft.** Its output is checked and turned into typed operations before anything changes. A Google Form is created only when you click **Create GForm**.

## Built with clean design

- **Easy to extend.** Each kind of request has its own `IntentHandler`. A new feature is a new handler, not a longer `if` chain.
- **Swappable AI.** Features depend on the `AiProvider` interface. Amazon Bedrock and an offline rule-based engine both implement it.
- **One job per class.** Controllers handle HTTP, services hold the rules, and repositories hold the SQL.
- **History is kept.** Every change adds an immutable version, so nothing is overwritten.
- **Secure by default.** Passwords are hashed with scrypt, Google tokens are encrypted, and requests pass origin checks and rate limits.

## Project structure

```
forms-ai/
├── backend/src/main/java/com/formsai/
│   ├── auth/          sign-up, login and sessions
│   ├── chat/          conversations, messages and intent handlers
│   ├── ai/            Amazon Bedrock and the offline engine
│   ├── form/          drafts, edits, validation and versions
│   ├── suggestion/    ideas for more questions
│   ├── publishing/    creates Google Forms
│   ├── sheet/         reads and updates Google Sheets
│   ├── google/        Google sign-in and encrypted tokens
│   ├── common/        errors, validation and helpers
│   └── config/        settings, database and security
└── frontend/src/
    ├── pages/         one component per screen
    ├── components/    chat, form editor, sidebar and shared UI
    ├── context/       session, theme and preferences
    ├── hooks/         reusable state logic
    ├── api/           calls to the backend
    └── styles/        design tokens and global CSS
```

---

## Run it

You need Java 17+, Node.js 20.19+ and PostgreSQL 13+.

**Get the code and create a database:**

```bash
git clone https://github.com/rahulhansraj-repo/forms-ai.git
cd forms-ai
createdb forms_ai
cp .env.example .env
```

**Fill in `.env`.** Set `DATABASE_URL`, and set `TOKEN_ENCRYPTION_KEY` to the output of `openssl rand -base64 32`. No AI key is needed, because the offline engine is the default there.

**Start the backend** (on Windows, use `.\mvnw.cmd`):

```bash
cd backend
./mvnw spring-boot:run
```

**Start the frontend** in a second terminal, then open http://localhost:3000:

```bash
cd frontend
npm install
npm run dev
```

**Connect Google** to publish forms and use sheets: enable the Forms and Sheets APIs, create a *Web application* OAuth client with the redirect URI `http://localhost:5000/auth/google/callback`, and add its ID and secret to `.env`.

<details>
<summary><b>All settings</b></summary>

| Variable | Purpose | Default |
|---|---|---|
| `DATABASE_URL` | `postgres://user:password@host:5432/database` | required |
| `TOKEN_ENCRYPTION_KEY` | base64 key of 32 bytes; keep it stable | required |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | Google OAuth client | empty |
| `GOOGLE_REDIRECT_URI` | OAuth callback address | `http://localhost:5000/auth/google/callback` |
| `AI_PROVIDER` | `bedrock` or `rule-based` | `bedrock` if a key is set, otherwise `rule-based` |
| `BEDROCK_API_KEY`, `BEDROCK_REGION` | Amazon Bedrock access | empty, `ap-south-1` |
| `BEDROCK_MODELS` | models to try, in order | `zai.glm-5` |
| `APP_ENV` | `development`, `test` or `production` | `development` |
| `PORT` | backend port | `5000` |
| `FRONTEND_ORIGIN` | address the app is opened at | `http://localhost:3000` |
| `FRONTEND_DIST_DIRECTORY` | built frontend for the backend to serve | empty |
| `TRUST_PROXY` | `true` behind a reverse proxy | `false` |
| `DATABASE_SSL`, `DATABASE_MAX_CONNECTIONS` | database connection | `false`, `10` |
| `SESSION_TTL_HOURS` | how long a login lasts | `168` |

</details>

<details>
<summary><b>Deploy to Azure App Service</b></summary>

`.github/workflows/deploy.yml` builds both parts on every push to `main`. It deploys them when the repository variable `DEPLOY_TO_AZURE` is `true` and the Azure secrets are set. The Web App needs the **Java SE 17** runtime on Linux, the settings above, and these values:

| Setting | Value |
|---|---|
| `APP_ENV` | `production` |
| `FRONTEND_DIST_DIRECTORY` | `/home/site/wwwroot/frontend/dist` |
| `FRONTEND_ORIGIN` | public address of the app |
| `GOOGLE_REDIRECT_URI` | `<public address>/auth/google/callback` |
| `DATABASE_SSL`, `TRUST_PROXY` | `true` |
| `SCM_DO_BUILD_DURING_DEPLOYMENT` | `false` |

</details>

---

<p align="center">
  Designed and built by <a href="https://github.com/rahulhansraj-repo"><b>H Rahul Hansraj</b></a><br>
  ⭐ If you find this useful, a star is appreciated.
</p>
