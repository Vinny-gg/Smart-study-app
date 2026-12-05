# Smart Study

Smart Study is a Java desktop study app built with JavaFX and SQLite. Create study sets, practice with editable flashcards, take automatically generated multiple-choice quizzes, and track your progress locally.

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
```

## Features

- Create, edit, and delete study sets and flashcards.
- Review cards with reveal, previous/next, shuffle, and persisted Known/Needs Review status.
- Generate randomized quizzes from a set, with same-set distractors, shuffled answers, immediate feedback, and persisted results.
- Review known/review card counts, quiz totals and averages, last study activity, and individual quiz-attempt history.
- Switch between light and dark themes; your theme preference is saved.
