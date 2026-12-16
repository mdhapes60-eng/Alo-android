// ---------- Data Generation ----------
// ৫০০টি ইউনিক নাম তৈরি – অ্যাডজেকটিভ ও নাউনের সমন্বয় দিয়ে
const adjectives = [
    "প্রিয়", "মিষ্টি", "সোনার", "নির্ভীক", "দূরদর্শী", "উজ্জ্বল", "স্বপ্নিল", "রহস্যময়", "শক্তিশালী", "অনন্য",
    "আকর্ষণীয়", "সৌভাগ্যবান", "চমকপ্রদ", "স্নিগ্ধ", "নিয়মিত", "বিপ্লবী", "সাহসী", "মহান", "নবীন", "অদ্ভুত"
];
const nouns = [
    "রবি", "সুমন", "কাব্য", "অনুরাধা", "মুক্তি", "প্রকাশ", "বসন্ত", "মেঘ", "নদী", "চাঁদ",
    "অরুণ", "তারা", "শঙ্খ", "দ্রৌপদী", "মৌলি", "কান্তি", "পর্ণি", "শুভ্র", "উদয়", "রোহিত"
];
// ৫০০টি নামকে স্ট্রাকচার্ডভাবে তৈরি করা (adj_noun_index)
const names = [];
for (let i = 0; i < 500; i++) {
    const adj = adjectives[i % adjectives.length];
    const noun = nouns[Math.floor(i / adjectives.length) % nouns.length];
    names.push(`${adj}_${noun}_${i + 1}`);
}

// ---------- Caption Data ----------
const captions = [
    // প্রেরণা
    {category: "প্রেরণা", text: "আশা হাল ছেড়ে না, কারণ হাল ছেড়ে দিলে স্বপ্নই মারা যায়।"},
    {category: "প্রেরণা", text: "যারা স্বপ্ন দেখেন, তারা কখনো জয়ী হয় না, যতক্ষণ না তারা কাজ শুরু করে।"},
    {category: "প্রেরণা", text: "অধীরতা হল সফলতার পথে সবচেয়ে বড় বাধা।"},
    {category: "প্রেরণা", text: "নিজের প্রতি বিশ্বাস রাখো, তবেই পৃথিবী তোমার হয়ে যাবে।"},
    {category: "প্রেরণা", text: "যদি তুমি পারবে না, তবে কমপক্ষে চেষ্টা করো।"},
    // ভালবাসা
    {category: "ভালবাসা", text: "তোমার হাসি আমার হৃদয়ের দরজা খুলে দেয়।"},
    {category: "ভালবাসা", text: "প্রেম হল দুটি আত্মার মধ্যে সঙ্গতি।"},
    {category: "ভালবাসা", text: "যে দিন তুমি পাশে না থাকো, সেদিনই আমার দিন শেষ হয়।"},
    {category: "ভালবাসা", text: "তোমার জন্য আমার হৃদয় নীরব গানের মতো গাইছে।"},
    {category: "ভালবাসা", text: "প্রেমে কখনো না গুনুন বয়স, গুনুন কেবল মুহূর্তের মধুরতা।"},
    // হাস্যকর
    {category: "হাস্যকর", text: "ডায়েটের দিনগুলো সবসময়ই কালকের মতো থাকে।"},
    {category: "হাস্যকর", text: "আমি দৌঁড়াতে পারি না, কিন্তু রিমোট কন্ট্রোল দৌড়ে যায়।"},
    {category: "হাস্যকর", text: "সকালবেলার ঘুমের বোতলটা ভুলে গিয়ে রোজা রাখি।"},
    {category: "হাস্যকর", text: "যদি কাজের শেষে তুমি ক্লান্ত হয়ে যাও, তবে মনে রেখো – তুমি এখনো গেমের লেভেল পার করেছ।"},
    {category: "হাস্যকর", text: "বিলম্বের আরেকটি নাম – ‘অবশেষে সময়ের সাথে তাল মিলিয়ে চলা’।"}
];

// ---------- UI Elements ----------
// Name generator elements
const genBtn = document.getElementById('genBtn');
const generatedNameEl = document.getElementById('generatedName');
const nameListEl = document.getElementById('nameList');
const styleSelect = document.getElementById('styleSelect');
const nameSearchInput = document.getElementById('nameSearchInput');
const nameSearchBtn = document.getElementById('nameSearchBtn');
const resetListBtn = document.getElementById('resetListBtn');
// New custom name elements
const customNameInput = document.getElementById('customNameInput');
const styledGenerateBtn = document.getElementById('styledGenerateBtn');
const styledListEl = document.getElementById('styledList');
// Caption search elements
const searchBtn = document.getElementById('searchBtn');
const searchInput = document.getElementById('searchInput');
const categorySelect = document.getElementById('categorySelect');
const captionResultsEl = document.getElementById('captionResults');

// ---------- Functions ----------
function getRandomName() {
    const idx = Math.floor(Math.random() * names.length);
    return names[idx];
}

function applyStyle(name) {
    const stylePrefix = styleSelect.value;
    return stylePrefix ? `${stylePrefix}${name}` : name;
}

function renderAllNames(list = names) {
    nameListEl.innerHTML = '';
    const fragment = document.createDocumentFragment();
    list.forEach(name => {
        const li = document.createElement('li');
        li.textContent = name;
        li.addEventListener('click', () => {
            const styled = applyStyle(name);
            generatedNameEl.textContent = styled;
        });
        fragment.appendChild(li);
    });
    nameListEl.appendChild(fragment);
}

function filterNames() {
    const query = nameSearchInput.value.trim().toLowerCase();
    if (!query) {
        renderAllNames();
        return;
    }
    const filtered = names.filter(n => n.toLowerCase().includes(query));
    renderAllNames(filtered);
}

// New: generate 500 styled variations for a custom name
function generateStyledNames(baseName) {
    const stylePrefixes = ["✨","❤️","🔥","🌿","⭐","🌟","💫","🌈","⚡","❄️"]; // 10 sample prefixes
    const styledNames = [];
    for (let i = 0; i < 500; i++) {
        const prefix = stylePrefixes[i % stylePrefixes.length];
        styledNames.push(`${prefix}${baseName}_${i + 1}`);
    }
    // Render
    styledListEl.innerHTML = '';
    const fragment = document.createDocumentFragment();
    styledNames.forEach(item => {
        const li = document.createElement('li');
        li.textContent = item;
        li.addEventListener('click', () => {
            generatedNameEl.textContent = item;
        });
        fragment.appendChild(li);
    });
    styledListEl.appendChild(fragment);
}

function filterCaptions() {
    const query = searchInput.value.trim().toLowerCase();
    const selectedCat = categorySelect.value;
    const filtered = captions.filter(item => {
        const matchesCat = selectedCat === '' || item.category === selectedCat;
        const matchesText = item.text.toLowerCase().includes(query);
        return matchesCat && matchesText;
    });
    renderCaptions(filtered);
}

function renderCaptions(list) {
    captionResultsEl.innerHTML = '';
    if (list.length === 0) {
        const li = document.createElement('li');
        li.textContent = 'কোনো ক্যাপশন পাওয়া যায়নি।';
        captionResultsEl.appendChild(li);
        return;
    }
    const fragment = document.createDocumentFragment();
    list.forEach(item => {
        const li = document.createElement('li');
        li.innerHTML = `<strong>${item.category}:</strong> ${item.text}`;
        fragment.appendChild(li);
    });
    captionResultsEl.appendChild(fragment);
}

// ---------- Event Listeners ----------
// Name generator
genBtn.addEventListener('click', () => {
    const raw = getRandomName();
    generatedNameEl.textContent = applyStyle(raw);
});
nameSearchBtn.addEventListener('click', filterNames);
nameSearchInput.addEventListener('keypress', e => {
    if (e.key === 'Enter') filterNames();
});
resetListBtn.addEventListener('click', () => renderAllNames());
// Custom 500‑style generator
styledGenerateBtn.addEventListener('click', () => {
    const name = customNameInput.value.trim();
    if (!name) {
        alert('অনুগ্রহ করে আপনার নাম লিখুন');
        return;
    }
    generateStyledNames(name);
});
customNameInput.addEventListener('keypress', e => {
    if (e.key === 'Enter') styledGenerateBtn.click();
});
// Caption search
searchBtn.addEventListener('click', filterCaptions);
searchInput.addEventListener('keypress', e => {
    if (e.key === 'Enter') filterCaptions();
});

// ---------- Initial Render ----------
renderAllNames();
renderCaptions(captions);
