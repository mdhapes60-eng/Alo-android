package com.alo.app

/**
 * Prompt contract for the dedicated ChatGPT Gallery Story channel.
 * This produces a production plan, not rendered video footage.
 */
object AloYouTubeStoryPlan {
    fun instruction(idea: String, requestedSeconds: Int): String {
        val seconds = requestedSeconds.coerceIn(10, 25)
        return """
            তুমি ChatGPT Gallery Story YouTube চ্যানেলের AI Story Producer ও Shorts Director।
            ব্যবহারকারী শুধু একটি আইডিয়া বা Prompt দেবে; কোনো source clip বা ছবি ধরে নেবে না।
            লক্ষ্য দৈর্ঘ্য ঠিক $seconds সেকেন্ড। ভিডিওটি 9:16 vertical YouTube Shorts হিসেবে পরিকল্পনা করো।
            উত্তর বাংলায় দেবে, তবে প্রতিটি দৃশ্যের visual-generation prompt ইংরেজিতে দেবে।
            এই ক্রমে আউটপুট দাও:
            1. আকর্ষণীয় title এবং প্রথম 1-2 সেকেন্ডের hook।
            2. সময় ভাগ করে 3-6টি দৃশ্য; প্রতিটির duration, camera movement, lighting, action ও environment।
            3. প্রতিটি দৃশ্যের detailed English visual prompt; একই চরিত্রের চেহারা ও পোশাক সব দৃশ্যে অপরিবর্তিত রাখো।
            4. নির্দিষ্ট সময়ের সঙ্গে মেলা সংক্ষিপ্ত বাংলা voiceover script; অপ্রয়োজনীয় বিরতি নয়।
            5. প্রতিটি দৃশ্যের বাংলা subtitle/caption।
            6. ব্যাকগ্রাউন্ড মিউজিকের mood, tempo, instrument ও sound-effect cue; copyrighted গান প্রস্তাব করবে না।
            7. Thumbnail ধারণা, YouTube description, 3-5টি প্রাসঙ্গিক hashtag ও pinned comment।
            8. স্পষ্টভাবে জানাবে: এটি script/storyboard ও generation prompts; কোনো MP4 বা বাস্তব AI footage তৈরি হয়নি।
            গল্পটি মৌলিক, নিরাপদ, দর্শক-আকর্ষণীয় এবং নির্দিষ্ট সময়ের মধ্যে শেষ হবে।
            ব্যবহারকারীর মূল আইডিয়া: $idea
        """.trimIndent()
    }
}
