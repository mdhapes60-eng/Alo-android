// Simple offline HTML5 Canvas Quiz Game
// No external dependencies – works completely offline.

const canvas = document.getElementById('quizCanvas');
const ctx = canvas.getContext('2d');

// ---------------------------------------------------------------------------
// Data – list of quiz questions. Feel free to extend.
// ---------------------------------------------------------------------------
const QUESTIONS = [
  {
    question: 'What is the capital of France?',
    choices: ['Berlin', 'London', 'Paris', 'Rome'],
    answer: 2
  },
  {
    question: 'Which planet is known as the Red Planet?',
    choices: ['Earth', 'Mars', 'Jupiter', 'Saturn'],
    answer: 1
  },
  {
    question: 'Who wrote "Hamlet"?',
    choices: ['Charles Dickens', 'William Shakespeare', 'Leo Tolstoy', 'Mark Twain'],
    answer: 1
  },
  {
    question: 'What is 7 × 8?',
    choices: ['54', '56', '58', '60'],
    answer: 1
  },
  {
    question: 'Which language runs in the browser?',
    choices: ['Python', 'C++', 'JavaScript', 'Rust'],
    answer: 2
  }
];

// ---------------------------------------------------------------------------
// Game state
// ---------------------------------------------------------------------------
let currentIdx = 0;
let score = 0;
let awaitingNext = false; // true while feedback is shown
let feedbackTime = 0; // timestamp when feedback started

// Visual constants
const PADDING = 20;
const CHOICE_HEIGHT = 50;
const CHOICE_GAP = 15;
const FONT_FAMILY = 'Arial';

function draw() {
  ctx.clearRect(0, 0, canvas.width, canvas.height);
  ctx.fillStyle = '#fff';
  ctx.font = '24px ' + FONT_FAMILY;
  ctx.textAlign = 'center';

  if (currentIdx >= QUESTIONS.length) {
    // Game over screen
    ctx.fillText('Game Over!', canvas.width / 2, canvas.height / 2 - 40);
    ctx.fillText(`Score: ${score} / ${QUESTIONS.length}`, canvas.width / 2, canvas.height / 2);
    ctx.font = '20px ' + FONT_FAMILY;
    ctx.fillText('Tap / Press any key to restart', canvas.width / 2, canvas.height / 2 + 40);
    return;
  }

  const q = QUESTIONS[currentIdx];
  // Draw question
  ctx.fillText(q.question, canvas.width / 2, PADDING + 30);

  // Draw choices as rectangles
  const startY = PADDING + 70;
  q.choices.forEach((choice, i) => {
    const y = startY + i * (CHOICE_HEIGHT + CHOICE_GAP);
    // Background
    ctx.fillStyle = '#555';
    ctx.fillRect(PADDING, y, canvas.width - 2 * PADDING, CHOICE_HEIGHT);
    // Text
    ctx.fillStyle = '#fff';
    ctx.font = '20px ' + FONT_FAMILY;
    ctx.textBaseline = 'middle';
    ctx.fillText(`${i + 1}. ${choice}`, canvas.width / 2, y + CHOICE_HEIGHT / 2);
  });

  // If we are showing feedback, overlay a semi‑transparent color
  if (awaitingNext) {
    const elapsed = performance.now() - feedbackTime;
    const alpha = Math.min(elapsed / 500, 0.5);
    ctx.fillStyle = `rgba(0,0,0,${alpha})`;
    ctx.fillRect(0, 0, canvas.width, canvas.height);
  }
}

function getChoiceAt(y) {
  const startY = PADDING + 70;
  for (let i = 0; i < QUESTIONS[currentIdx].choices.length; i++) {
    const top = startY + i * (CHOICE_HEIGHT + CHOICE_GAP);
    const bottom = top + CHOICE_HEIGHT;
    if (y >= top && y <= bottom) return i;
  }
  return -1;
}

function submitAnswer(choiceIdx) {
  if (awaitingNext) return; // ignore while feedback is shown
  const correct = choiceIdx === QUESTIONS[currentIdx].answer;
  if (correct) score++;
  // Show feedback for 0.8 seconds
  awaitingNext = true;
  feedbackTime = performance.now();
  // Flash green/red background
  ctx.fillStyle = correct ? 'rgba(0,200,0,0.4)' : 'rgba(200,0,0,0.4)';
  ctx.fillRect(0, 0, canvas.width, canvas.height);
  setTimeout(() => {
    awaitingNext = false;
    currentIdx++;
    draw();
  }, 800);
}

// ---------------------------------------------------------------------------
// Input handling – mouse, touch and keyboard
// ---------------------------------------------------------------------------
canvas.addEventListener('click', (e) => {
  const rect = canvas.getBoundingClientRect();
  const y = e.clientY - rect.top;
  const choice = getChoiceAt(y);
  if (choice !== -1) submitAnswer(choice);
});

canvas.addEventListener('touchend', (e) => {
  const touch = e.changedTouches[0];
  const rect = canvas.getBoundingClientRect();
  const y = touch.clientY - rect.top;
  const choice = getChoiceAt(y);
  if (choice !== -1) submitAnswer(choice);
  e.preventDefault();
}, {passive: false});

window.addEventListener('keydown', (e) => {
  if (currentIdx >= QUESTIONS.length) {
    // Restart on any key after game over
    currentIdx = 0;
    score = 0;
    draw();
    return;
  }
  const key = e.key;
  if (key >= '1' && key <= '4') {
    const idx = parseInt(key, 10) - 1;
    if (idx < QUESTIONS[currentIdx].choices.length) submitAnswer(idx);
  }
});

// ---------------------------------------------------------------------------
// Main loop – we use requestAnimationFrame to keep canvas sharp on resize
// ---------------------------------------------------------------------------
function loop() {
  draw();
  requestAnimationFrame(loop);
}

// Initial draw
loop();
