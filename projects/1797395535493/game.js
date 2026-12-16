// Quiz data – 10 real general‑knowledge questions
const QUESTIONS = [
  {
    question: "What is the capital city of Australia?",
    options: ["Sydney", "Melbourne", "Canberra", "Perth"],
    answer: 2
  },
  {
    question: "Which element has the chemical symbol ‘Fe’?",
    options: ["Fluorine", "Iron", "Francium", "Fermium"],
    answer: 1
  },
  {
    question: "Who wrote the novel ‘1984’?",
    options: ["Aldous Huxley", "George Orwell", "Ray Bradbury", "Jules Verne"],
    answer: 1
  },
  {
    question: "What is the largest planet in our Solar System?",
    options: ["Saturn", "Jupiter", "Neptune", "Earth"],
    answer: 1
  },
  {
    question: "In which year did the Berlin Wall fall?",
    options: ["1989", "1991", "1985", "1993"],
    answer: 0
  },
  {
    question: "Which language is primarily spoken in Brazil?",
    options: ["Spanish", "Portuguese", "French", "English"],
    answer: 1
  },
  {
    question: "How many continents are there on Earth?",
    options: ["5", "6", "7", "8"],
    answer: 2
  },
  {
    question: "Who painted the Mona Lisa?",
    options: ["Vincent Van Gogh", "Pablo Picasso", "Leonardo da Vinci", "Claude Monet"],
    answer: 2
  },
  {
    question: "What is the hardest natural substance on Earth?",
    options: ["Gold", "Diamond", "Iron", "Granite"],
    answer: 1
  },
  {
    question: "Which ocean lies on the east coast of the United States?",
    options: ["Pacific", "Indian", "Arctic", "Atlantic"],
    answer: 3
  }
];

let currentIdx = 0;
let score = 0;

// DOM Elements
const startScreen = document.getElementById('start-screen');
const questionScreen = document.getElementById('question-screen');
const resultScreen = document.getElementById('result-screen');
const startBtn = document.getElementById('start-btn');
const nextBtn = document.getElementById('next-btn');
const restartBtn = document.getElementById('restart-btn');
const questionText = document.getElementById('question-text');
const optionsDiv = document.getElementById('options');
const feedbackDiv = document.getElementById('feedback');
const currentQSpan = document.getElementById('current-question');
const totalQSpan = document.getElementById('total-questions');
const totalQSpan2 = document.getElementById('total-questions-2');
const finalScoreSpan = document.getElementById('final-score');

totalQSpan.textContent = QUESTIONS.length;
totalQSpan2.textContent = QUESTIONS.length;

function showScreen(screen) {
  startScreen.classList.add('hidden');
  questionScreen.classList.add('hidden');
  resultScreen.classList.add('hidden');
  screen.classList.remove('hidden');
}

function startQuiz() {
  currentIdx = 0;
  score = 0;
  renderQuestion();
  showScreen(questionScreen);
}

function renderQuestion() {
  const q = QUESTIONS[currentIdx];
  questionText.textContent = q.question;
  currentQSpan.textContent = currentIdx + 1;
  // Clear previous options
  optionsDiv.innerHTML = '';
  q.options.forEach((opt, i) => {
    const btn = document.createElement('button');
    btn.className = 'option-btn';
    btn.textContent = opt;
    btn.dataset.index = i;
    btn.addEventListener('click', onOptionSelected);
    optionsDiv.appendChild(btn);
  });
  feedbackDiv.classList.add('hidden');
  nextBtn.classList.add('hidden');
}

function onOptionSelected(e) {
  const selectedIdx = Number(e.currentTarget.dataset.index);
  const correctIdx = QUESTIONS[currentIdx].answer;
  // Disable all option buttons
  const allButtons = optionsDiv.querySelectorAll('button');
  allButtons.forEach(btn => btn.disabled = true);

  if (selectedIdx === correctIdx) {
    e.currentTarget.classList.add('correct');
    feedbackDiv.textContent = 'Correct! 🎉';
    score++;
  } else {
    e.currentTarget.classList.add('wrong');
    // Highlight the correct answer as well
    allButtons[correctIdx].classList.add('correct');
    feedbackDiv.textContent = 'Oops, that’s wrong.';
  }
  feedbackDiv.classList.remove('hidden');
  nextBtn.classList.remove('hidden');
}

function nextQuestion() {
  currentIdx++;
  if (currentIdx < QUESTIONS.length) {
    renderQuestion();
  } else {
    showResult();
  }
}

function showResult() {
  finalScoreSpan.textContent = score;
  showScreen(resultScreen);
}

// Event Listeners
startBtn.addEventListener('click', startQuiz);
nextBtn.addEventListener('click', nextQuestion);
restartBtn.addEventListener('click', startQuiz);
