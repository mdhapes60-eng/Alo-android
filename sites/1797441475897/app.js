document.addEventListener('DOMContentLoaded', function () {
    // Elements
    const counterValueEl = document.getElementById('counterValue');
    const incrementBtn = document.getElementById('incrementBtn');
    const decrementBtn = document.getElementById('decrementBtn');
    const resetBtn = document.getElementById('resetBtn');
    const progressBar = document.getElementById('progressBar');
    const nameForm = document.getElementById('nameForm');
    const userNameInput = document.getElementById('userName');
    const formMessage = document.getElementById('formMessage');

    // State
    let count = 0;
    const GOAL = 100;

    // Update UI helper
    function updateUI() {
        counterValueEl.textContent = count;
        const progress = Math.min(count, GOAL);
        progressBar.value = progress;
    }

    // Handlers
    incrementBtn.addEventListener('click', function () {
        count++;
        updateUI();
    });

    decrementBtn.addEventListener('click', function () {
        if (count > 0) {
            count--;
            updateUI();
        }
    });

    resetBtn.addEventListener('click', function () {
        count = 0;
        updateUI();
    });

    nameForm.addEventListener('submit', function (e) {
        e.preventDefault();
        const name = userNameInput.value.trim();
        if (name.length === 0) {
            formMessage.textContent = '⚠️ Name cannot be empty.';
            formMessage.style.color = 'red';
            userNameInput.focus();
        } else {
            formMessage.textContent = `✅ Hello, ${name}!`;
            formMessage.style.color = 'green';
            nameForm.reset();
        }
    });

    // Navigation – smooth section toggle (for browsers without CSS scroll-behavior)
    const navLinks = document.querySelectorAll('.nav-link');
    navLinks.forEach(link => {
        link.addEventListener('click', function (e) {
            e.preventDefault();
            const targetId = this.getAttribute('href').substring(1);
            const targetEl = document.getElementById(targetId);
            if (targetEl) {
                targetEl.scrollIntoView({ behavior: 'smooth' });
            }
        });
    });

    // Initial render
    updateUI();
});