# Smart Study

Smart Study is a Java desktop study app built with JavaFX and SQLite. Create study sets, practice with editable flashcards, take automatically generated multiple-choice quizzes, and track your progress locally.

The repository also includes a browser-based edition in `web/`, configured for one-click static hosting on Render. It saves data in that browser's local storage; use Export/Import to move or back up your study data. Browser data is not shared between visitors or devices.

New desktop and browser installations include an **Image Generation and GANs** study set with 19 defined terms. Existing databases and browsers receive the set once without replacing their saved study content.

On the browser dashboard, choose **Create from file** for local text-pattern card creation, or **Create with AI** to identify important concepts and infer definitions from context. Both support PDF, DOCX, TXT, Markdown, and CSV; PDF and Word readers load from a CDN, and scanned/image-only PDFs need OCR first. AI mode sends the extracted text (up to 50,000 characters) to Google Gemini after you confirm. The configured Gemini free tier may use submitted content to improve Google products; do not use confidential files. Review and edit the generated cards.

## Deploy the web edition to Render

1. In Render, choose **New → Blueprint** and connect the `Vinny-gg/Smart-study-app` GitHub repository. The `render.yaml` blueprint creates the free static site from `web/` and the Node AI service from `api/`.
2. Set `GEMINI_API_KEY` in the `smart-study-ai-api` service's Render environment variables. Create the key in Google AI Studio and keep it in Render; never add it to browser code or GitHub. `ALLOWED_ORIGINS` is set to `https://smart-study-ggrw.onrender.com`; update it if Render gives your static site a different URL.
3. After deployment completes, open the `onrender.com` URL Render provides.
4. The default `gemini-4-hydrogen` model is listed with free-tier access in Google’s pricing documentation, but free-tier quotas and availability can change. Google may use free-tier content to improve products. The AI service limits each request to 50,000 characters, each IP to five requests per ten minutes, and all users together to 30 requests per day.
5. Use **Export** periodically to download a JSON backup. To continue on another browser, use **Import** and select that backup.

The Render site is the browser edition; the JavaFX application remains available for local and Docker use below.

## Requirements

- Java 17 or newer
- Maven 3.8 or newer

## Run

```bash
mvn clean javafx:run
```

The app creates `smartstudy.db` in the current working directory the first time it starts. SQLite foreign keys are enabled for every connection, and study-set deletions cascade to their flashcards, progress, and quiz attempts.

## Test

```bash
mvn test
```

## Run with Docker

The container targets `linux/amd64` (JavaFX's Maven distribution does not publish the Linux ARM64 artifacts used by this build) and includes Java 17, Maven, JavaFX's Linux display libraries, a virtual display, and a browser-based VNC viewer. Docker Desktop on Apple Silicon runs the image through its amd64 emulation. The SQLite database is kept in a named Docker volume.

```bash
docker compose up --build
```

Open [http://localhost:6080/vnc.html?autoconnect=true&resize=scale](http://localhost:6080/vnc.html?autoconnect=true&resize=scale) to use the desktop app. The viewer port is bound to localhost and is not exposed to the network. Press `Ctrl+C` to stop the app.

To delete the saved database, remove the `smart-study-data` Docker volume with `docker compose down --volumes`.

## Project structure

```text
src/main/java/com/smartstudy/
  Main.java
  controllers/  JavaFX screens and interactions
  database/     SQLite connection and schema initialization
  managers/     Study-set, flashcard, quiz, and progress operations
  models/       StudySet, Flashcard, Quiz, and QuizAttempt data models
src/main/resources/styles.css
src/test/java/  Focused database and study-flow tests
web/            Static browser edition for Render hosting
api/            Small Node service that keeps the Gemini API key server-side
render.yaml     Render Blueprint for the static site
```

## Features

- Create, edit, and delete study sets and flashcards.
- Review cards with reveal, previous/next, shuffle, and persisted Known/Needs Review status.
- Generate randomized quizzes from a set, with same-set distractors, shuffled answers, immediate feedback, and persisted results.
- Review known/review card counts, quiz totals and averages, last study activity, and individual quiz-attempt history.
- Switch between light and dark themes; your theme preference is saved.
