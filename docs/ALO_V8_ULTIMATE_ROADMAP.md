# ALO V8 Ultimate — Engineering Roadmap

This document records the agreed product scope. It is a target, not a claim that every capability is already implemented.

## Non-negotiable compatibility
- Preserve ALO V7 capabilities, Creator Studio, existing chat and the existing Live Voice conversation interface.
- Keep the current single Live Voice interface as the voice control surface; do not add a separate All-Agent section.
- Prefer free, local, open-source and on-device tools. No paid API may be a hard requirement.
- Use Android Accessibility/UI automation only with explicit user enablement, visible state checks and platform-compliant interactions. Never bypass login, OTP, consent, paywalls or platform safeguards.
- Ask for confirmation before publishing, sending, deleting, calling, purchasing or changing account/security settings.
- Never report a build, upload, publish or automation as successful until the result is verified.

## Product engines
1. Autonomous Studio: app, game and website project generation; source editing; repair; preview; build/export; progress, autosave and recovery.
2. Game creation: progressively richer 2D/3D scenes, world sectors, characters, vehicles, NPCs, missions, physics and lighting. Scope must match available engine, assets, device memory and build capacity; do not promise AAA-scale multiplayer from a prompt.
3. Video Editing: media import, timeline, trim/split, transitions, audio, captions, export and long-video-to-shorts clipping, using available on-device tools/libraries.
4. Gallery-to-Video: user-selected gallery media analysis, story assembly, long-form video, voiceover/music where licensed, thumbnail, title, description and hashtags.
5. Publishing & social automation: prepare and, where officially supported or safely UI-automatable, publish to YouTube, Facebook and TikTok; verify each platform result independently.
6. Creator intelligence: audience analytics, smart scheduling, trend research/prediction, comment reply drafting/approved automation, multi-channel monetization tracking, live-stream assistance, thumbnails, content repurposing and personalized audience insights.
7. Cloud backup: optional free-tier/local-first project backup with clear quota, privacy and restore behavior.
8. Voice & phone agent: custom voice commands through existing Live Voice; Accessibility screen reading/control with permission and user-visible verification.
9. Personality & avatar: preserve current mood/personality behavior and improve contextual responses, expressions and lip sync without replacing the existing voice interface.
10. Reliability: low-memory mode, task chunking, foreground/background progress, autosave, crash recovery and isolated project failures.

## Implementation and acceptance gates
- Work in cohesive increments on the existing branch, preserving V7 behavior.
- Each engine must have a real implementation path, dependency/permission explanation, failure handling and tests where feasible.
- Distinguish local draft/export from actual public publishing; platform API access or authenticated UI may be unavailable.
- Test APK installation/build, generated app APK, website preview/publish, game preview/export, media import/edit/export, permissions and low-memory behavior.
- Release only after CI succeeds, release artifact exists, signature is checked, and functional limitations are documented.
- Do not claim unfinished roadmap items are implemented. The final APK must be a verified artifact from the final source revision.
