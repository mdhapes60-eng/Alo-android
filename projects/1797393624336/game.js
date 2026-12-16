document.addEventListener('DOMContentLoaded', function () {
  const questions = [
    { q: 'What is the capital of France?', a: ['Paris', 'London', 'Berlin', 'Madrid'], c: 0 },
    { q: '2 + 2 equals?', a: ['3', '4', '5', '22'], c: 1 },
    { q: 'Which language runs in the browser?', a: ['Python', 'C++', 'JavaScript', 'Go'], c: 2 }
  ];

  let current = 0;
  let score = 0;

  const questionEl = document.getElementById('question');
  const optionsEl = document.getElementById('options');
  const nextBtn = document.getElementById('nextBtn');
  const resultEl = document.getElementById('result');

  function renderQuestion() {
    const q = questions[current];
    questionEl.textContent = q.q;
    optionsEl.innerHTML = '';
    q.a.forEach((opt, idx) => {
      const div = document.createElement('div');
      div.className = 'option';
      div.textContent = opt;
      div.dataset.idx = idx;
      div.addEventListener('click', selectOption);
      optionsEl.appendChild(div);
    });
    nextBtn.disabled = true;
  }

  function selectOption(e) {
    const selected = e.currentTarget;
    // deselect previous
    const previously = optionsEl.querySelector('.selected');
    if (previously) previously.classList.remove('selected');
    selected.classList.add('selected');
    nextBtn.disabled = false;
  }

  nextBtn.addEventListener('click', function () {
    const selected = optionsEl.querySelector('.selected');
    if (!selected) return;
    const answerIdx = parseInt(selected.dataset.idx, 10);
    if (answerIdx === questions[current].c) score++;
    current++;
    if (current < questions.length) {
      renderQuestion();
    } else {
      showResult();
    }
  });

  function showResult() {
    questionEl.classList.add('hidden');
    optionsEl.classList.add('hidden');
    nextBtn.classList.add('hidden');
    resultEl.classList.remove('hidden');
    resultEl.textContent = `You scored ${score} out of ${questions.length}`;
  }

  renderQuestion();
});