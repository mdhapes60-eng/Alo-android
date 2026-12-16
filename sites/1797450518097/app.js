// app.js – Facebook‑style name & Bangla caption generator

// ---------- Helper data ----------
const fbPrefixes = ["xX", "_", "The", "Real", "Official", "_", "*", "~", "✦", "✪"];
const fbSuffixes = ["Xx", "_", "_", "99", "_", "_", "✦", "✪", "_", "_" ];
const banglaPhrases = [
    "যাত্রা শেষ না হলে থেমে থাকা মানে কি?",
    "প্রতিটি সূর্যোদয় নতুন সম্ভাবনা নিয়ে আসে।",
    "হাসি ছড়াও, দুনিয়া বদলে যাবে!",
    "মনের শান্তি হল সবচেয়ে মূল্যবান সম্পদ।",
    "যে কাজের জন্য তুমি স্বপ্ন দেখো, সেটি করা উচিত।",
    "বিকাশের পথে ছোট পদক্ষেপই বড় পরিবর্তন নিয়ে আসে।",
    "যে পথে তুমি হাঁটো, সেটিই তোমার গল্পের শুরু।",
    "অনুপ্রেরণা পেতে পার্কের গাছের ছায়া পর্যাপ্ত।",
    "সফলতা হল ধারাবাহিক প্রচেষ্টা ও সঠিক দৃষ্টিভঙ্গি।",
    "নিজের প্রতি বিশ্বাস রাখো, সবকিছু সম্ভব।"
];

// ---------- DOM references ----------
const nameInput = document.getElementById('name-input');
const generateNameBtn = document.getElementById('generate-name-btn');
const fbNameOutput = document.getElementById('fb-name-output');

const captionInput = document.getElementById('caption-input');
const generateCaptionBtn = document.getElementById('generate-caption-btn');
const banglaCaptionOutput = document.getElementById('bangla-caption-output');

// ---------- Functions ----------
function randomItem(arr) {
    return arr[Math.floor(Math.random() * arr.length)];
}

function generateFbStyleName(name) {
    if (!name) return "দয়া করে নাম লিখুন";
    const prefix = randomItem(fbPrefixes);
    const suffix = randomItem(fbSuffixes);
    // Ensure no double underscores or duplicate symbols for visual tidiness
    const cleanPrefix = prefix.replace(/^_+|_+$/g, "");
    const cleanSuffix = suffix.replace(/^_+|_+$/g, "");
    return `${cleanPrefix}${name}${cleanSuffix}`;
}

function generateBanglaCaption(text) {
    if (!text) return "কিছু লিখুন, তারপর ক্যাপশন জেনারেট করুন";
    const phrase = randomItem(banglaPhrases);
    // Combine user text with a random Bengali phrase.
    return `${text.trim()} – ${phrase}`;
}

// ---------- Event listeners ----------
generateNameBtn.addEventListener('click', () => {
    const name = nameInput.value.trim();
    const result = generateFbStyleName(name);
    fbNameOutput.textContent = result;
});

generateCaptionBtn.addEventListener('click', () => {
    const txt = captionInput.value.trim();
    const result = generateBanglaCaption(txt);
    banglaCaptionOutput.textContent = result;
});

// Allow pressing "Enter" inside the inputs to trigger generation
nameInput.addEventListener('keydown', (e) => {
    if (e.key === 'Enter') generateNameBtn.click();
});
captionInput.addEventListener('keydown', (e) => {
    if (e.key === 'Enter') generateCaptionBtn.click();
});

// ---------- Accessibility enhancements ----------
// Focus styles are handled by the browser, but we add ARIA live regions for dynamic output.
fbNameOutput.setAttribute('aria-live', 'polite');
banglaCaptionOutput.setAttribute('aria-live', 'polite');
