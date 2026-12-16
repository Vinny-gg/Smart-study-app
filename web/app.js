"use strict";

(() => {
  const STORAGE_KEY = "smart-study-web-v1";
  const SEED_VERSION_KEY = "smart-study-seed-image-generation-gans-v1";
  const THEME_KEY = "smart-study-web-theme";
  const BUILT_IN_SET_TITLE = "Image Generation and GANs";
  const BUILT_IN_CARDS = [
    ["Synthetic training dataset", "A collection of artificially generated or modified examples used to train or supplement a model, often when real data is limited, sensitive, or costly to collect."],
    ["Computational efficiency", "How effectively a model uses computing resources such as processing time, memory, and energy to train or generate images."],
    ["Style adherence", "The degree to which generated images consistently follow a requested visual style, such as a medium, artist-inspired look, or set of design traits."],
    ["Biases", "Systematic skews in training data or model behavior that can cause generated images to overrepresent, underrepresent, or stereotype people and subjects."],
    ["Activation function", "A function applied to a neural network unit's weighted input that introduces nonlinearity, allowing the network to learn complex patterns."],
    ["Backpropagation", "A training procedure that calculates how each model parameter contributed to an error and propagates gradients backward through the network using the chain rule."],
    ["Gradient descent", "An optimization method that repeatedly adjusts model parameters in the direction that reduces the loss, using gradients of that loss."],
    ["Epoch", "One complete pass through all examples in a training dataset."],
    ["Transparency", "How clearly a model's training data, design, limitations, and generated-content practices are communicated and made understandable."],
    ["GAN (generative adversarial network)", "A generative model made of two neural networks, a generator and a discriminator, trained in competition so the generator learns to create realistic samples."],
    ["Generator", "The network in a GAN that transforms a noise vector or other input into a synthetic sample, such as an image."],
    ["Discriminator", "The network in a GAN that evaluates samples and predicts whether they come from the training data or were produced by the generator."],
    ["Noise vector", "A vector of randomly sampled numbers supplied to a generator; different vectors can produce different synthetic outputs."],
    ["Adversarial dynamic", "The competitive training feedback between a GAN's generator and discriminator, where each network's improvement challenges the other."],
    ["Mode collapse", "A GAN failure in which the generator produces only a narrow range of outputs and misses much of the variety present in the training data."],
    ["Hybrid model", "A model that combines components or methods from different model families to use their complementary strengths."],
    ["VAE (variational autoencoder)", "A generative model whose encoder maps input data to a probability distribution in a latent space and whose decoder reconstructs or generates data from samples in that space."],
    ["Latent space", "A learned, usually lower-dimensional representation where points encode meaningful features of data; nearby points often correspond to similar outputs."],
    ["Flow-based model", "A generative model that uses a sequence of invertible transformations to map a simple probability distribution to complex data, while allowing exact likelihood calculations."]
  ];
  const AI_API_URL = window.SMART_STUDY_AI_API_URL ??
    (["localhost", "127.0.0.1"].includes(window.location.hostname)
      ? "http://localhost:3000"
      : "https://smart-study-ai-api.onrender.com");
  const main = document.querySelector("#main");
  const dialog = document.querySelector("#edit-dialog");
  const backupInput = document.querySelector("#backup-file");
  const sourceInput = document.querySelector("#source-file");
  const toast = document.querySelector("#toast");
  const state = { data: { sets: [] }, page: "dashboard", setId: null, cardIndex: 0, revealed: false, quiz: null };
  let toastTimer;
  let pdfJsPromise;
  let mammothPromise;

  function showToast(message) {
    toast.textContent = message;
    toast.classList.add("visible");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toast.classList.remove("visible"), 3500);
  }

  function escapeHtml(value) {
    return String(value ?? "").replace(/[&<>"']/g, character => ({
      "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
    })[character]);
  }

  function newId() {
    return globalThis.crypto?.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(16).slice(2)}`;
  }

  function loadData() {
    let data;
    try {
      const saved = localStorage.getItem(STORAGE_KEY);
      data = saved ? normalizeData(JSON.parse(saved)) : { sets: [] };
    } catch (error) {
      showToast(`Could not load saved data: ${error.message}`);
      return { sets: [] };
    }
    try {
      if (localStorage.getItem(SEED_VERSION_KEY) !== "1") {
        if (!data.sets.some(set => set.title === BUILT_IN_SET_TITLE)) {
          data.sets.push({
            id: newId(),
            title: BUILT_IN_SET_TITLE,
            description: "Key concepts in image generation, neural network training, GANs, and related generative models.",
            createdAt: new Date().toISOString(),
            cards: BUILT_IN_CARDS.map(([front, back]) => ({
              id: newId(),
              front,
              back,
              status: "NEEDS_REVIEW",
              createdAt: new Date().toISOString()
            })),
            attempts: [],
            lastStudiedAt: null
          });
        }
        localStorage.setItem(STORAGE_KEY, JSON.stringify(data));
        localStorage.setItem(SEED_VERSION_KEY, "1");
      }
    } catch (error) {
      showToast(`Could not add the built-in study set: ${error.message}`);
    }
    return data;
  }

  function normalizeData(parsed) {
    if (!parsed || !Array.isArray(parsed.sets)) throw new Error("The saved study data has an invalid format.");
    return {
      sets: parsed.sets.map(set => {
        if (!set || typeof set !== "object" || typeof set.title !== "string" ||
            !Array.isArray(set.cards) || set.cards.some(card =>
              !card || typeof card !== "object" || typeof card.front !== "string" || typeof card.back !== "string")) {
          throw new Error("A study set or flashcard has an invalid format.");
        }
        return {
          id: String(set.id ?? newId()),
          title: String(set.title ?? "Untitled set"),
          description: String(set.description ?? ""),
          createdAt: String(set.createdAt ?? new Date().toISOString()),
          cards: set.cards.map(card => ({
            id: String(card.id ?? newId()),
            front: String(card.front ?? ""),
            back: String(card.back ?? ""),
            status: card.status === "KNOWN" ? "KNOWN" : "NEEDS_REVIEW",
            createdAt: String(card.createdAt ?? new Date().toISOString())
          })),
          attempts: Array.isArray(set.attempts) ? set.attempts.filter(attempt =>
            attempt && Number.isFinite(attempt.score) && Number.isFinite(attempt.totalQuestions) &&
            attempt.totalQuestions > 0 && attempt.score >= 0 && attempt.score <= attempt.totalQuestions
          ).map(attempt => ({
            score: attempt.score,
            totalQuestions: attempt.totalQuestions,
            percentage: attempt.score * 100 / attempt.totalQuestions,
            completedAt: String(attempt.completedAt ?? new Date().toISOString())
          })) : [],
          lastStudiedAt: set.lastStudiedAt ? String(set.lastStudiedAt) : null
        };
      })
    };
  }

  function persist() {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state.data));
      return true;
    } catch (error) {
      showToast(`Could not save your changes: ${error.message}. Export a backup and free browser storage.`);
      return false;
    }
  }

  function getSet(setId = state.setId) {
    return state.data.sets.find(set => set.id === setId) ?? null;
  }

  function formatDate(date) {
    if (!date) return "Not studied yet";
    const parsed = new Date(date);
    return Number.isNaN(parsed.getTime()) ? "Date unavailable" : parsed.toLocaleString(undefined, {
      dateStyle: "medium", timeStyle: "short"
    });
  }

  function setTheme(theme) {
    const selected = theme === "dark" ? "dark" : "light";
    document.documentElement.dataset.theme = selected;
    document.querySelector('[data-action="theme"]').textContent = selected === "dark" ? "Light mode" : "Dark mode";
    try {
      localStorage.setItem(THEME_KEY, selected);
    } catch (error) {
      showToast(`Could not save your theme preference: ${error.message}`);
    }
  }

  function renderHeader() {
    document.querySelectorAll(".nav-button").forEach(button => {
      button.classList.toggle("active", (state.page === "dashboard" && button.dataset.action === "home") ||
        (state.page === "progress" && button.dataset.action === "progress"));
    });
  }

  function renderDashboard() {
    const cardCount = state.data.sets.reduce((sum, set) => sum + set.cards.length, 0);
    const quizCount = state.data.sets.reduce((sum, set) => sum + set.attempts.length, 0);
    const sets = state.data.sets.map(set => {
      const canQuiz = set.cards.length >= 2 && new Set(set.cards.map(card => card.back)).size >= 2;
      return `
        <article class="study-card">
          <div class="study-card-top">
            <div>
              <h3>${escapeHtml(set.title)}</h3>
              <p class="muted">${set.cards.length} ${set.cards.length === 1 ? "flashcard" : "flashcards"}</p>
            </div>
            <div class="card-actions">
              <button class="button secondary small" data-action="edit-set" data-id="${escapeHtml(set.id)}">Edit</button>
              <button class="button danger small" data-action="delete-set" data-id="${escapeHtml(set.id)}">Delete</button>
            </div>
          </div>
          <p class="muted">${escapeHtml(set.description || "No description yet.")}</p>
          <div class="card-actions">
            <button class="button secondary" data-action="study" data-id="${escapeHtml(set.id)}">Flashcards</button>
            <button class="button primary" data-action="start-quiz" data-id="${escapeHtml(set.id)}" ${canQuiz ? "" : "disabled"}
              title="${canQuiz ? "" : "Add at least two cards with different answers to quiz."}">Take quiz</button>
          </div>
        </article>`;
    }).join("");

    main.innerHTML = `
      <section class="page-heading">
        <div><h1>Your study dashboard</h1><p class="subtitle">Build a routine, one small session at a time.</p></div>
        <div class="page-actions">
          <button class="button secondary" data-action="create-from-file">Create from file</button>
          <button class="button secondary" data-action="ai-create-from-file" title="Use AI to identify concepts and infer definitions">Create with AI</button>
          <button class="button primary" data-action="new-set">+ New study set</button>
        </div>
      </section>
      <section class="stats-grid" aria-label="Study totals">
        <article class="stat-card"><span class="stat-label">STUDY SETS</span><strong class="stat-value">${state.data.sets.length}</strong></article>
        <article class="stat-card"><span class="stat-label">FLASHCARDS</span><strong class="stat-value">${cardCount}</strong></article>
        <article class="stat-card"><span class="stat-label">QUIZZES COMPLETED</span><strong class="stat-value">${quizCount}</strong></article>
      </section>
      <section aria-labelledby="sets-heading">
        <div class="section-heading"><h2 id="sets-heading">Your study sets</h2></div>
        ${sets
          ? `<div class="study-grid">${sets}</div>`
          : `<div class="empty-card"><h2>A fresh start</h2><p class="muted">Create your first study set, then add cards to start learning.</p></div>`}
      </section>`;
  }

  function renderFlashcards() {
    const set = getSet();
    if (!set) return navigate("dashboard");
    const cards = set.cards;
    if (!cards.length) {
      main.innerHTML = `
        <div class="screen-header">
          <button class="button secondary" data-action="home">← Dashboard</button>
          <div><h1>${escapeHtml(set.title)} · Flashcards</h1><p class="subtitle">Add your first question and answer.</p></div>
        </div>
        <div class="empty-card"><h2>No flashcards yet</h2><p class="muted">Add a card to start reviewing this set.</p>
          <button class="button primary" data-action="new-card">+ Add flashcard</button></div>`;
      return;
    }
    state.cardIndex = Math.min(state.cardIndex, cards.length - 1);
    const card = cards[state.cardIndex];
    main.innerHTML = `
      <div class="screen-header">
        <button class="button secondary" data-action="home">← Dashboard</button>
        <div><h1>${escapeHtml(set.title)} · Flashcards</h1><p class="subtitle">Reveal the answer and mark how well you know it.</p></div>
      </div>
      <section class="flashcard-screen">
        <div class="flashcard-toolbar">
          <span class="flashcard-counter">${state.cardIndex + 1} / ${cards.length}</span>
          <div class="card-actions">
            <button class="button secondary small" data-action="shuffle">⇄ Shuffle</button>
            <button class="button secondary small" data-action="new-card">+ Add card</button>
            <button class="button secondary small" data-action="edit-card" data-id="${escapeHtml(card.id)}">Edit</button>
            <button class="button danger small" data-action="delete-card" data-id="${escapeHtml(card.id)}">Delete</button>
          </div>
        </div>
        <article class="flashcard">
          <span class="flashcard-label">QUESTION</span>
          <div class="flashcard-question">${escapeHtml(card.front)}</div>
          ${state.revealed ? `<div class="flashcard-answer">${escapeHtml(card.back)}</div>` : ""}
        </article>
        <div class="flashcard-controls">
          <button class="button secondary" data-action="previous" ${state.cardIndex === 0 ? "disabled" : ""}>← Previous</button>
          <button class="button secondary" data-action="reveal">${state.revealed ? "Hide answer" : "Reveal answer"}</button>
          <button class="button secondary" data-action="next" ${state.cardIndex === cards.length - 1 ? "disabled" : ""}>Next →</button>
        </div>
        <div class="status-controls">
          <button class="button review" data-action="mark-review">↻ Needs review</button>
          <button class="button success" data-action="mark-known">✓ Known</button>
          <span class="muted">Current status: ${card.status === "KNOWN" ? "Known" : "Needs Review"}</span>
        </div>
      </section>`;
  }

  function renderQuiz() {
    const quiz = state.quiz;
    const question = quiz?.questions[quiz.index];
    if (!question) return navigate("dashboard");
    main.innerHTML = `
      <div class="screen-header">
        <button class="button secondary" data-action="home">← Exit quiz</button>
        <div><h1>${escapeHtml(quiz.title)} · Quiz</h1><p class="subtitle">Choose the best answer. Feedback appears right away.</p></div>
      </div>
      <section class="quiz-screen">
        <div class="quiz-progress">QUESTION ${quiz.index + 1} OF ${quiz.questions.length}</div>
        <h2 class="quiz-prompt">${escapeHtml(question.prompt)}</h2>
        <div class="quiz-options">
          ${question.options.map(option => {
            const resultClass = quiz.answered
              ? option === question.answer ? "correct" : option === quiz.selected ? "incorrect" : ""
              : "";
            return `<button class="quiz-option ${resultClass}" data-action="answer" data-answer="${escapeHtml(option)}" ${quiz.answered ? "disabled" : ""}>${escapeHtml(option)}</button>`;
          }).join("")}
        </div>
        <p class="quiz-feedback ${quiz.answered ? (quiz.correct ? "correct" : "incorrect") : ""}" aria-live="polite">
          ${quiz.answered ? quiz.correct ? "Correct — nice work!" : `Not quite. The answer is: ${escapeHtml(question.answer)}` : ""}
        </p>
        <button class="button primary" data-action="next-question" ${quiz.answered ? "" : "disabled"}>
          ${quiz.index === quiz.questions.length - 1 ? "Finish quiz" : "Next question →"}
        </button>
      </section>`;
  }

  function renderQuizResult() {
    const quiz = state.quiz;
    const percentage = Math.round(quiz.score * 100 / quiz.questions.length);
    main.innerHTML = `
      <section class="result-card">
        <span class="eyebrow">QUIZ COMPLETE</span>
        <strong class="result-score">${quiz.score} / ${quiz.questions.length}</strong>
        <h2>${percentage}% correct</h2>
        <p class="muted">${percentage === 100 ? "Perfect score! Keep it up." : "Every attempt helps strengthen what you know."}</p>
        <button class="button primary" data-action="home">Back to dashboard</button>
      </section>`;
  }

  function renderProgress() {
    const cards = state.data.sets.map(set => {
      const known = set.cards.filter(card => card.status === "KNOWN").length;
      const needsReview = set.cards.length - known;
      const average = set.attempts.length
        ? Math.round(set.attempts.reduce((sum, attempt) => sum + attempt.percentage, 0) / set.attempts.length)
        : null;
      const history = [...set.attempts].reverse().map(attempt => `
        <div class="history-row"><span>${escapeHtml(formatDate(attempt.completedAt))}</span>
          <span>${attempt.score}/${attempt.totalQuestions} · ${Math.round(attempt.percentage)}%</span></div>`).join("");
      return `
        <article class="panel progress-card">
          <h3>${escapeHtml(set.title)}</h3>
          <div class="progress-facts">
            <span>${known} known</span><span>${needsReview} to review</span>
            <span>${set.attempts.length} ${set.attempts.length === 1 ? "quiz" : "quizzes"}</span>
            <span>${average === null ? "—" : `${average}%`} average score</span>
          </div>
          <p class="muted">Last flashcard review: ${escapeHtml(formatDate(set.lastStudiedAt))}</p>
          ${history ? `<div><span class="eyebrow">QUIZ HISTORY</span><div class="history-list">${history}</div></div>` : ""}
        </article>`;
    }).join("");
    main.innerHTML = `
      <section class="page-heading"><div><h1>Learning progress</h1><p class="subtitle">A clear view of your practice across your study sets.</p></div></section>
      ${cards ? `<section class="progress-list">${cards}</section>` :
        `<div class="empty-card"><h2>Your progress starts here</h2><p class="muted">Create a study set and start reviewing cards or taking quizzes.</p></div>`}`;
  }

  function render() {
    renderHeader();
    if (state.page === "dashboard") renderDashboard();
    else if (state.page === "flashcards") renderFlashcards();
    else if (state.page === "quiz") renderQuiz();
    else if (state.page === "quiz-result") renderQuizResult();
    else renderProgress();
  }

  function navigate(page) {
    state.page = page;
    if (page === "dashboard" || page === "progress") state.quiz = null;
    render();
    main.focus({ preventScroll: true });
  }

  function openSetDialog(set = null) {
    dialog.innerHTML = `
      <form class="modal-form" method="dialog" id="set-form">
        <h2 class="modal-heading">${set ? "Edit study set" : "Create a study set"}</h2>
        <label class="field">Name<input name="title" maxlength="100" required placeholder="e.g. Biology midterm" value="${escapeHtml(set?.title ?? "")}"></label>
        <label class="field">Description<textarea name="description" maxlength="500" placeholder="What are you studying?">${escapeHtml(set?.description ?? "")}</textarea></label>
        <div class="modal-actions"><button class="button secondary" type="button" data-action="close-dialog">Cancel</button>
        <button class="button primary" type="submit">${set ? "Save changes" : "Create set"}</button></div>
      </form>`;
    dialog.showModal();
    dialog.querySelector("#set-form").addEventListener("submit", event => {
      event.preventDefault();
      const form = new FormData(event.currentTarget);
      const title = String(form.get("title") ?? "").trim();
      if (!title) return showToast("Study set name cannot be empty.");
      const description = String(form.get("description") ?? "").trim();
      if (set) {
        set.title = title;
        set.description = description;
      } else {
        state.data.sets.push({ id: newId(), title, description, createdAt: new Date().toISOString(), cards: [], attempts: [], lastStudiedAt: null });
      }
      persist();
      dialog.close();
      navigate("dashboard");
    });
    dialog.querySelector('input[name="title"]').focus();
  }

  function openCardDialog(set, card = null) {
    dialog.innerHTML = `
      <form class="modal-form" method="dialog" id="card-form">
        <h2 class="modal-heading">${card ? "Edit flashcard" : "Add flashcard"}</h2>
        <label class="field">Front<input name="front" maxlength="1000" required placeholder="Question or term" value="${escapeHtml(card?.front ?? "")}"></label>
        <label class="field">Back<textarea name="back" maxlength="2000" required placeholder="Answer or definition">${escapeHtml(card?.back ?? "")}</textarea></label>
        <div class="modal-actions"><button class="button secondary" type="button" data-action="close-dialog">Cancel</button>
        <button class="button primary" type="submit">Save card</button></div>
      </form>`;
    dialog.showModal();
    dialog.querySelector("#card-form").addEventListener("submit", event => {
      event.preventDefault();
      const form = new FormData(event.currentTarget);
      const front = String(form.get("front") ?? "").trim();
      const back = String(form.get("back") ?? "").trim();
      if (!front || !back) return showToast("Both the question and answer are required.");
      if (card) {
        card.front = front;
        card.back = back;
      } else {
        set.cards.push({ id: newId(), front, back, status: "NEEDS_REVIEW", createdAt: new Date().toISOString() });
        state.cardIndex = set.cards.length - 1;
      }
      persist();
      dialog.close();
      state.revealed = false;
      render();
    });
    dialog.querySelector('input[name="front"]').focus();
  }

  function getFileExtension(file) {
    return file.name.split(".").pop().toLowerCase();
  }

  async function loadPdfJs() {
    pdfJsPromise ??= import("https://cdn.jsdelivr.net/npm/pdfjs-dist@4.10.38/build/pdf.min.mjs")
      .catch(error => {
        pdfJsPromise = null;
        throw new Error(`Could not load the PDF reader: ${error.message}`);
      });
    const pdfjs = await pdfJsPromise;
    pdfjs.GlobalWorkerOptions.workerSrc =
      "https://cdn.jsdelivr.net/npm/pdfjs-dist@4.10.38/build/pdf.worker.min.mjs";
    return pdfjs;
  }

  function loadMammoth() {
    if (window.mammoth) return Promise.resolve(window.mammoth);
    mammothPromise ??= new Promise((resolve, reject) => {
      const script = document.createElement("script");
      script.src = "https://cdn.jsdelivr.net/npm/mammoth@1.9.0/mammoth.browser.min.js";
      script.onload = () => window.mammoth
        ? resolve(window.mammoth)
        : reject(new Error("The Word document reader did not load."));
      script.onerror = () => reject(new Error("Could not load the Word document reader. Check your internet connection and try again."));
      document.head.append(script);
    }).catch(error => {
      mammothPromise = null;
      throw error;
    });
    return mammothPromise;
  }

  async function extractFileText(file, extension) {
    if (file.size > 15 * 1024 * 1024) {
      throw new Error("Please choose a file smaller than 15 MB.");
    }

    if (extension === "pdf") {
      const pdfjs = await loadPdfJs();
      const pdf = await pdfjs.getDocument({ data: new Uint8Array(await file.arrayBuffer()) }).promise;
      if (pdf.numPages > 150) throw new Error("Please use a PDF with 150 pages or fewer.");
      const pages = [];
      for (let pageNumber = 1; pageNumber <= pdf.numPages; pageNumber++) {
        const page = await pdf.getPage(pageNumber);
        const content = await page.getTextContent();
        pages.push(content.items.map(item => `${item.str}${item.hasEOL ? "\n" : " "}`).join(""));
      }
      return pages.join("\n");
    }

    if (extension === "docx") {
      const mammoth = await loadMammoth();
      const result = await mammoth.extractRawText({ arrayBuffer: await file.arrayBuffer() });
      return result.value;
    }

    if (["txt", "md", "markdown", "csv"].includes(extension)) return file.text();
    throw new Error("Supported files: PDF, DOCX, TXT, Markdown, and CSV.");
  }

  function parseCsvRow(row) {
    const fields = [];
    let field = "";
    let quoted = false;
    for (let index = 0; index < row.length; index++) {
      const character = row[index];
      if (character === '"' && quoted && row[index + 1] === '"') {
        field += '"';
        index++;
      } else if (character === '"') {
        quoted = !quoted;
      } else if (character === "," && !quoted) {
        fields.push(field.trim());
        field = "";
      } else {
        field += character;
      }
    }
    fields.push(field.trim());
    return fields;
  }

  function cleanStudyText(text) {
    return text
      .replace(/\u0000/g, "")
      .replace(/\r\n?/g, "\n")
      .replace(/```[\s\S]*?```/g, " ")
      .replace(/\[([^\]]+)\]\([^)]+\)/g, "$1")
      .replace(/!\[([^\]]*)\]\([^)]+\)/g, "$1")
      .replace(/^\s{0,3}#{1,6}\s*/gm, "")
      .replace(/^\s*[-*+]\s+/gm, "")
      .replace(/[*_~`]/g, "")
      .replace(/[ \t]+/g, " ")
      .trim();
  }

  function makeCardFromSentence(value) {
    const sentence = value.trim().replace(/^[\s"'“”]+|[\s"'“”]+$/g, "").replace(/[.!?]+$/, "");
    if (sentence.length < 20) return null;

    const explicitPair = sentence.match(/^(.{2,80}?)\s*(?:::|=>|->|[—–]|:| = )\s*(.{4,})$/);
    if (explicitPair && explicitPair[2].split(/\s+/).length >= 2) {
      return { front: `What is ${explicitPair[1].trim()}?`, back: explicitPair[2].trim() };
    }

    const definition = sentence.match(/^(.{2,80}?)\s+(is defined as|are defined as|refers to|means|describes|is|are)\s+(.{8,})$/i);
    if (definition && definition[3].split(/\s+/).length >= 2) {
      const questionWord = definition[2].toLowerCase() === "are" || definition[2].toLowerCase() === "are defined as" ? "are" : "is";
      return { front: `What ${questionWord} ${definition[1].trim()}?`, back: definition[3].trim() };
    }

    const relationship = sentence.match(/^(.{2,70}?)\s+(cause|causes|produce|produces|create|creates|contain|contains|include|includes|require|requires|use|uses|convert|converts|absorb|absorbs|release|releases|increase|increases|decrease|decreases|store|stores|transport|transports|protect|protects|surround|surrounds)\s+(.{3,})$/i);
    if (relationship) {
      const baseVerb = relationship[2].toLowerCase().replace(/s$/, "");
      return { front: `What does ${relationship[1].trim()} ${baseVerb}?`, back: relationship[3].trim() };
    }

    const words = [...sentence.matchAll(/[A-Za-z0-9][A-Za-z0-9'-]*/g)];
    const answerWord = [...words].reverse().find(match => match[0].length >= 4 &&
      !/^(about|after|also|been|being|from|into|more|most|only|other|same|some|such|than|that|their|there|these|they|this|through|under|were|what|when|where|which|while|with|within|would)$/i.test(match[0]));
    if (!answerWord || words.length < 7 || sentence.length < 40) return null;
    const answer = answerWord[0];
    const answerIndex = sentence.toLowerCase().lastIndexOf(answer.toLowerCase());
    return {
      front: `Complete the statement: ${sentence.slice(0, answerIndex)}____${sentence.slice(answerIndex + answer.length)}?`,
      back: answer
    };
  }

  function generateCards(text, isCsv) {
    if (text.length > 500_000) throw new Error("This file has too much text to process (maximum 500,000 characters).");

    if (isCsv) {
      const rows = text.split(/\n/).map(parseCsvRow).filter(row => row.length >= 2 && row[0] && row.slice(1).some(Boolean));
      const first = rows[0] ?? [];
      const hasHeader = /^(front|term|question|word)$/i.test(first[0]) &&
        /^(back|definition|answer|meaning)$/i.test(first[1] ?? "");
      const cards = (hasHeader ? rows.slice(1) : rows).slice(0, 150).map(row => ({
        front: row[0].slice(0, 1000),
        back: row.slice(1).filter(Boolean).join(", ").slice(0, 2000)
      })).filter(card => card.front && card.back);
      return cards;
    }

    const candidates = cleanStudyText(text)
      .split(/\n+/)
      .flatMap(line => line.match(/[^.!?]+[.!?]?/g) ?? [])
      .map(line => line.trim())
      .filter(Boolean);
    const unique = new Map();
    for (const candidate of candidates) {
      const card = makeCardFromSentence(candidate);
      if (!card || card.front.length > 1000 || card.back.length > 2000) continue;
      const key = `${card.front.toLowerCase()}\n${card.back.toLowerCase()}`;
      if (!unique.has(key)) unique.set(key, card);
      if (unique.size >= 150) break;
    }
    return [...unique.values()];
  }

  async function generateCardsWithAI(text) {
    if (text.length > 50_000) {
      throw new Error("AI import supports up to 50,000 characters at a time. Try a shorter document.");
    }
    let response;
    try {
      response = await fetch(`${AI_API_URL}/api/generate`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ text })
      });
    } catch {
      throw new Error("Could not reach the AI service. It may still be starting; wait a minute and try again.");
    }
    const result = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(result.error ?? `AI generation failed (HTTP ${response.status}).`);
    if (!Array.isArray(result.cards)) throw new Error("The AI service returned an invalid card list.");
    return result.cards
      .filter(card => card && typeof card.front === "string" && typeof card.back === "string")
      .map(card => ({ front: card.front.trim(), back: card.back.trim() }))
      .filter(card => card.front && card.back && card.front.length <= 1000 && card.back.length <= 2000)
      .slice(0, 40);
  }

  async function createSetFromFile(file, useAI = false) {
    try {
      showToast(`${useAI ? "Reading for AI" : "Reading"} ${file.name}…`);
      const extension = getFileExtension(file);
      const text = await extractFileText(file, extension);
      const cards = useAI ? await generateCardsWithAI(text) : generateCards(text, extension === "csv");
      if (!cards.length) {
        throw new Error("I couldn’t find enough text to make cards. Scanned PDFs need OCR; for text notes, try definition lines such as “Term: meaning.”");
      }
      const title = file.name.replace(/\.[^.]+$/, "").replace(/[_-]+/g, " ").trim().slice(0, 100) || "Imported notes";
      const set = {
        id: newId(),
        title,
        description: `Flashcards created from ${file.name}`,
        createdAt: new Date().toISOString(),
        cards: cards.map(card => ({
          id: newId(), front: card.front, back: card.back, status: "NEEDS_REVIEW", createdAt: new Date().toISOString()
        })),
        attempts: [],
        lastStudiedAt: null
      };
      state.data.sets.push(set);
      if (!persist()) {
        state.data.sets = state.data.sets.filter(item => item.id !== set.id);
        return;
      }
      state.setId = set.id;
      state.cardIndex = 0;
      state.revealed = false;
      navigate("flashcards");
      showToast(`Created ${cards.length} flashcards from ${file.name}. Review and edit them as needed.`);
    } catch (error) {
      showToast(`Could not create flashcards: ${error.message}`);
    }
  }

  function shuffle(items) {
    for (let index = items.length - 1; index > 0; index--) {
      const swap = Math.floor(Math.random() * (index + 1));
      [items[index], items[swap]] = [items[swap], items[index]];
    }
    return items;
  }

  function startQuiz(set) {
    if (set.cards.length < 2 || new Set(set.cards.map(card => card.back)).size < 2) {
      showToast("Add at least two cards with different answers before starting a quiz.");
      return;
    }
    const questions = shuffle([...set.cards]).map(card => {
      const distractors = [...new Set(set.cards.filter(other => other.id !== card.id).map(other => other.back))]
        .filter(answer => answer !== card.back);
      return { prompt: card.front, answer: card.back, options: shuffle([card.back, ...shuffle(distractors).slice(0, 3)]) };
    });
    state.quiz = { title: set.title, setId: set.id, questions, index: 0, score: 0, answered: false, correct: false, selected: null };
    navigate("quiz");
  }

  function finishQuiz() {
    const quiz = state.quiz;
    const set = getSet(quiz.setId);
    if (set) {
      set.attempts.push({
        score: quiz.score,
        totalQuestions: quiz.questions.length,
        percentage: quiz.score * 100 / quiz.questions.length,
        completedAt: new Date().toISOString()
      });
      persist();
    }
    state.page = "quiz-result";
    render();
  }

  function exportBackup() {
    const backup = { format: "smart-study-backup", version: 1, exportedAt: new Date().toISOString(), data: state.data };
    const blob = new Blob([JSON.stringify(backup, null, 2)], { type: "application/json" });
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = `smart-study-backup-${new Date().toISOString().slice(0, 10)}.json`;
    link.click();
    URL.revokeObjectURL(url);
    showToast("Study data backup downloaded.");
  }

  async function importBackup(file) {
    try {
      const backup = JSON.parse(await file.text());
      const imported = backup?.format === "smart-study-backup" ? backup.data : backup;
      const normalized = normalizeData(imported);
      if (!window.confirm("Importing replaces this browser's current study sets and quiz history. Continue?")) return;
      const previous = state.data;
      state.data = normalized;
      if (!persist()) {
        state.data = previous;
        return;
      }
      navigate("dashboard");
      showToast("Backup imported.");
    } catch (error) {
      showToast(`Could not import backup: ${error.message}`);
    } finally {
      backupInput.value = "";
    }
  }

  function handleAction(action, button) {
    const id = button.dataset.id;
    const set = id && action !== "edit-card" && action !== "delete-card" ? getSet(id) : getSet();
    switch (action) {
      case "home": navigate("dashboard"); break;
      case "progress": navigate("progress"); break;
      case "theme":
        setTheme(document.documentElement.dataset.theme === "dark" ? "light" : "dark");
        break;
      case "new-set": openSetDialog(); break;
      case "create-from-file":
        sourceInput.dataset.mode = "local";
        sourceInput.click();
        break;
      case "ai-create-from-file":
        if (window.confirm("AI import sends the document’s extracted text to Google Gemini to create study cards. The Gemini free tier may use submitted content to improve Google products; do not use confidential files. Continue?")) {
          sourceInput.dataset.mode = "ai";
          sourceInput.click();
        }
        break;
      case "edit-set": if (set) openSetDialog(set); break;
      case "delete-set":
        if (set && window.confirm(`Delete "${set.title}" and all its flashcards and quiz history?`)) {
          state.data.sets = state.data.sets.filter(item => item.id !== set.id);
          persist();
          render();
        }
        break;
      case "study":
        if (set) {
          state.setId = set.id;
          state.cardIndex = 0;
          state.revealed = false;
          navigate("flashcards");
        }
        break;
      case "start-quiz": if (set) startQuiz(set); break;
      case "new-card": if (set) openCardDialog(set); break;
      case "edit-card":
        if (set) {
          const card = set.cards.find(item => item.id === id);
          if (card) openCardDialog(set, card);
        }
        break;
      case "delete-card":
        if (set && window.confirm("Delete this flashcard? This cannot be undone.")) {
          set.cards = set.cards.filter(card => card.id !== id);
          state.cardIndex = Math.max(0, Math.min(state.cardIndex, set.cards.length - 1));
          state.revealed = false;
          persist();
          render();
        }
        break;
      case "reveal": state.revealed = !state.revealed; render(); break;
      case "previous": state.cardIndex--; state.revealed = false; render(); break;
      case "next": state.cardIndex++; state.revealed = false; render(); break;
      case "shuffle":
        if (set) shuffle(set.cards);
        state.cardIndex = 0;
        state.revealed = false;
        persist();
        render();
        break;
      case "mark-known":
      case "mark-review":
        if (set?.cards[state.cardIndex]) {
          set.cards[state.cardIndex].status = action === "mark-known" ? "KNOWN" : "NEEDS_REVIEW";
          set.lastStudiedAt = new Date().toISOString();
          persist();
          render();
        }
        break;
      case "answer":
        if (state.quiz && !state.quiz.answered) {
          const question = state.quiz.questions[state.quiz.index];
          state.quiz.selected = button.dataset.answer;
          state.quiz.correct = state.quiz.selected === question.answer;
          state.quiz.answered = true;
          if (state.quiz.correct) state.quiz.score++;
          render();
        }
        break;
      case "next-question":
        if (state.quiz?.answered) {
          if (state.quiz.index === state.quiz.questions.length - 1) finishQuiz();
          else {
            state.quiz.index++;
            state.quiz.answered = false;
            state.quiz.correct = false;
            state.quiz.selected = null;
            render();
          }
        }
        break;
      case "export": exportBackup(); break;
      case "import": backupInput.click(); break;
      case "close-dialog": dialog.close(); break;
      default: break;
    }
  }

  document.addEventListener("click", event => {
    const button = event.target.closest("[data-action]");
    if (!button || button.disabled) return;
    if (button.tagName === "A") event.preventDefault();
    handleAction(button.dataset.action, button);
  });
  backupInput.addEventListener("change", () => {
    if (backupInput.files?.[0]) importBackup(backupInput.files[0]);
  });
  sourceInput.addEventListener("change", () => {
    const file = sourceInput.files?.[0];
    const useAI = sourceInput.dataset.mode === "ai";
    sourceInput.dataset.mode = "local";
    if (file) createSetFromFile(file, useAI);
    sourceInput.value = "";
  });
  sourceInput.addEventListener("cancel", () => { sourceInput.dataset.mode = "local"; });
  dialog.addEventListener("click", event => {
    if (event.target === dialog) dialog.close();
  });
  document.addEventListener("keydown", event => {
    if (event.key === "Escape" && dialog.open) dialog.close();
  });

  state.data = loadData();
  try {
    setTheme(localStorage.getItem(THEME_KEY) ?? "light");
  } catch (error) {
    setTheme("light");
    showToast(`Theme preference could not be loaded: ${error.message}`);
  }
  render();
})();
