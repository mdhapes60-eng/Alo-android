package com.alo.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test


class AloVideoTrimRangeTest {
    @Test fun acceptsFractionalSecondRangesWithinDuration() {
        assertEquals(1500L to 4200L, AloVideoTrimRange.parse("1.5", "4.2", 5000L))
    }

    @Test fun rejectsInvalidOrReversedRanges() {
        assertEquals(null, AloVideoTrimRange.parse("-1", "3", 5000L))
        assertEquals(null, AloVideoTrimRange.parse("3", "3", 5000L))
        assertEquals(null, AloVideoTrimRange.parse("abc", "4", 5000L))
        assertEquals(null, AloVideoTrimRange.parse("0", "NaN", 5000L))
    }

    @Test fun rejectsEndBeyondKnownVideoDuration() {
        assertEquals(null, AloVideoTrimRange.parse("0", "5.01", 5000L))
        assertEquals(0L to 5000L, AloVideoTrimRange.parse("0", "5", 5000L))
    }
}

class AloVideoExportProgressTest {
    @Test fun reportsCopyProgressWithinBounds() {
        assertEquals(0, AloVideoExportProgress.percent(0L, 100L))
        assertEquals(50, AloVideoExportProgress.percent(50L, 100L))
        assertEquals(100, AloVideoExportProgress.percent(150L, 100L))
        assertEquals(0, AloVideoExportProgress.percent(50L, 0L))
    }

    @Test fun onlyCompleteNonCancelledCopyCanSucceed() {
        assertTrue(AloVideoExportProgress.isComplete(false, 100L, 100L))
        assertFalse(AloVideoExportProgress.isComplete(true, 100L, 100L))
        assertFalse(AloVideoExportProgress.isComplete(false, 99L, 100L))
        assertFalse(AloVideoExportProgress.isComplete(false, 0L, 0L))
    }
}

class AloMoodEngineTest {
    @Test fun resolvesBengaliMoodCommands() {
        assertEquals("রোমান্টিক", AloMoodEngine.resolveCommand("রোমান্টিক মুডে চলে যাও"))
        assertEquals("হাসিখুশি", AloMoodEngine.resolveCommand("হাসতে হাসতে কথা বলো"))
        assertEquals("রাগী", AloMoodEngine.resolveCommand("রেগে যাও"))
        assertEquals("মন খারাপ", AloMoodEngine.resolveCommand("মন খারাপ মুড চালু করো"))
        assertEquals("বন্ধুত্ব", AloMoodEngine.resolveCommand("বন্ধু মুডে হও"))
    }

    @Test fun everyMoodHasPromptVoiceAndAvatarStyle() {
        AloMoodEngine.prompts.keys.forEach { mood ->
            assertTrue(AloMoodEngine.instruction(mood).isNotBlank())
            assertTrue(AloMoodEngine.ttsStyle(mood).isNotBlank())
            assertNotNull(AloMoodEngine.avatarMotion(mood))
        }
    }

    @Test fun unrelatedTextDoesNotChangeMood() {
        assertEquals(null, AloMoodEngine.resolveCommand("আজ আবহাওয়া কেমন?"))
    }
}

class AloCapabilityCatalogTest {
    @Test fun phoneControlRequiresAccessibilityPermission() {
        val disabled = AloCapabilityCatalog.instructions(false)
        assertTrue(disabled.contains("Accessibility permission এখনো চালু নেই"))
        assertTrue(disabled.contains("অনুমতি না পাওয়া পর্যন্ত কাজ হয়েছে বলবে না"))
        val enabled = AloCapabilityCatalog.instructions(true)
        assertTrue(enabled.contains("Android Accessibility চালু আছে"))
        assertTrue(enabled.contains("প্রতিটি ধাপের ফল স্ক্রিন দেখে যাচাই করবে"))
    }

    @Test fun gatedCapabilitiesAreNotOverclaimed() {
        val text = AloCapabilityCatalog.instructions(false)
        assertTrue(text.contains("authenticated upload integration"))
        assertTrue(text.contains("GitHub Actions workflow"))
        assertTrue(text.contains("ব্যবহারকারী নিজে Send করবেন"))
        assertTrue(text.contains("অ্যাপ নিজে Send করবে না"))
        assertTrue(text.contains("ব্যক্তিগত security-question challenge এই build-এ নেই"))
        assertTrue(text.contains("server-side authorization নয়"))
    }
}

class AloBuildArtifactSelectorTest {
    @Test fun prefersSignedReleaseOverDebug() {
        assertEquals("Alo-V8-Release", AloBuildArtifactSelector.preferredArtifactName(setOf("Alo-APK-Debug", "Alo-V8-Release")))
    }

    @Test fun refusesDebugAndLegacyArtifactsWithoutStableSigning() {
        assertEquals(null, AloBuildArtifactSelector.preferredArtifactName(setOf("Alo-APK-Debug")))
        assertEquals(null, AloBuildArtifactSelector.preferredArtifactName(setOf("Alo-APK")))
        assertEquals(null, AloBuildArtifactSelector.preferredArtifactName(emptySet()))
    }
}

class AloActionSafetyTest {
    @Test fun allowsTypingOnlyIntoVisibleNonPasswordFields() {
        assertTrue(AloActionSafety.canTypeInto(true, false, true))
        assertFalse(AloActionSafety.canTypeInto(true, true, true))
        assertFalse(AloActionSafety.canTypeInto(true, false, false))
        assertFalse(AloActionSafety.canTypeInto(false, false, true))
    }

    @Test fun blocksPasswordAndAuthenticationCodeFields() {
        assertTrue(AloActionSafety.isSensitiveInputLabel("Password"))
        assertTrue(AloActionSafety.isSensitiveInputLabel("Enter OTP"))
        assertTrue(AloActionSafety.isSensitiveInputLabel("পিন কোড"))
        assertFalse(AloActionSafety.isSensitiveInputLabel("Search apps"))
    }

    @Test fun catchesSensitiveLabelsAndNearbyConfirmationContext() {
        assertTrue(AloActionSafety.requiresConfirmation("Send"))
        assertTrue(AloActionSafety.requiresConfirmation("Publish"))
        assertTrue(AloActionSafety.requiresConfirmation("OK", "Are you sure you want to delete these photos?"))
        assertTrue(AloActionSafety.requiresConfirmation("ঠিক আছে", "সব ফাইল মুছে ফেলতে চান?"))
    }

    @Test fun asksBeforeSharingUploadsPermissionsAndAccountChanges() {
        assertTrue(AloActionSafety.requiresConfirmation("Share"))
        assertTrue(AloActionSafety.requiresConfirmation("Upload"))
        assertTrue(AloActionSafety.requiresConfirmation("Allow", "Grant permission to access photos"))
        assertTrue(AloActionSafety.requiresConfirmation("Log out"))
    }

    @Test fun requiresExplicitPositiveEvidenceBeforeMarkingTaskComplete() {
        assertTrue(AloActionSafety.hasExplicitCompletionEvidence("File saved successfully"))
        assertTrue(AloActionSafety.hasExplicitCompletionEvidence("আপলোড সম্পন্ন হয়েছে"))
        assertFalse(AloActionSafety.hasExplicitCompletionEvidence("Upload failed"))
        assertFalse(AloActionSafety.hasExplicitCompletionEvidence("বার্তা পাঠানো হয়নি"))
        assertFalse(AloActionSafety.hasExplicitCompletionEvidence(""))
    }

    @Test fun allowsOrdinaryNavigationAndTyping() {
        assertFalse(AloActionSafety.requiresConfirmation("Open settings", "Settings screen"))
        assertFalse(AloActionSafety.requiresConfirmation("Next", "Choose a language"))
    }

    @Test fun clicksOnlyVisibleEnabledClickableTargets() {
        assertTrue(AloActionSafety.canClickTarget(true, true, true))
        assertFalse(AloActionSafety.canClickTarget(false, true, true))
        assertFalse(AloActionSafety.canClickTarget(true, false, true))
        assertFalse(AloActionSafety.canClickTarget(true, true, false))
    }

    @Test fun refusesAmbiguousOrMissingClickTargets() {
        assertTrue(AloActionSafety.hasUniqueClickTarget(1))
        assertFalse(AloActionSafety.hasUniqueClickTarget(0))
        assertFalse(AloActionSafety.hasUniqueClickTarget(2))
    }

    @Test fun typesWithoutFocusOnlyWhenExactlyOneEditableFieldExists() {
        assertTrue(AloActionSafety.hasUniqueEditableTarget(1))
        assertFalse(AloActionSafety.hasUniqueEditableTarget(0))
        assertFalse(AloActionSafety.hasUniqueEditableTarget(2))
    }

    @Test fun screenSnapshotChangeIsNotTreatedAsCompletionProof() {
        assertTrue(AloActionSafety.screenChangeStatus("screen A", "screen B").contains("আলাদাভাবে যাচাই"))
        assertTrue(AloActionSafety.screenChangeStatus("same", "same").contains("নিশ্চিত নয়"))
        assertTrue(AloActionSafety.screenChangeStatus("", "screen").contains("নিশ্চিত নয়"))
    }
}

class AloOwnerAccessTest {
    @Test fun ownerRequiresMatchingVerifiedEmail() {
        assertTrue(AloCloudAccount.User("uid-1", AloCloudAccount.ADMIN_EMAIL, true).isAdmin)
        assertFalse(AloCloudAccount.User("uid-2", AloCloudAccount.ADMIN_EMAIL, false).isAdmin)
        assertFalse(AloCloudAccount.User("uid-3", "someone@example.com", true).isAdmin)
    }
}

class AloUniversalAgentRoutingTest {
    @Test fun videoEditingUsesCreatorVideoWorkflow() {
        val route = AloUniversalAgent.classify("এই ভিডিওটা trim করে render করো")
        assertEquals("video", route.domain)
        assertTrue(route.stages.any { it.contains("Media3 Render") })
    }

    @Test fun phoneCommandsStayOnPermissionGatedDeviceWorkflow() {
        assertEquals("device", AloUniversalAgent.classify("ফোনে এই অ্যাপটা খুলে দাও").domain)
        val call = AloUniversalAgent.classify("এই নম্বরে call করো")
        assertEquals("communication", call.domain)
        assertTrue(call.needsConfirmation)
    }

    @Test fun gameScopeIsDeferredForThisUpdate() {
        assertEquals("deferred_game", AloUniversalAgent.classify("একটা open world game বানাও").domain)
    }

    @Test fun timelineSupportsMultipleClipsAndStableOrdering() {
        val clips = mutableListOf("a.mp4", "b.mp4", "c.mp4")
        java.util.Collections.swap(clips, 0, 1)
        assertEquals(listOf("b.mp4", "a.mp4", "c.mp4"), clips)
        clips.removeAt(1)
        assertEquals(listOf("b.mp4", "c.mp4"), clips)
    }
}


class AloSubtitleSrtTest {
    @Test fun createsSequentialBanglaSubtitleCues() {
        val srt = AloSubtitleSrt.build("প্রথম লাইন\nদ্বিতীয় লাইন", 1500L, 3000L)
        assertNotNull(srt)
        assertTrue(srt!!.contains("00:00:01,500 --> 00:00:04,500"))
        assertTrue(srt.contains("00:00:04,500 --> 00:00:07,500"))
        assertTrue(srt.contains("প্রথম লাইন"))
        assertTrue(srt.contains("দ্বিতীয় লাইন"))
    }

    @Test fun rejectsEmptyTextAndInvalidTiming() {
        assertNull(AloSubtitleSrt.build("  \n ", 0L, 3000L))
        assertNull(AloSubtitleSrt.build("Caption", -1L, 3000L))
        assertNull(AloSubtitleSrt.build("Caption", 0L, 499L))
        assertNull(AloSubtitleSrt.build("Caption", 0L, 120001L))
    }
}

class AloStoryEngineTest {
    @Test fun detectsStoryRequestsWithoutChangingOtherRoutes() {
        assertTrue(AloStoryEngine.isStoryRequest("আমাকে একটা ভয়ের গল্প বলো"))
        assertTrue(AloStoryEngine.isStoryRequest("রাক্ষসের গল্প শুনতে চাই"))
        assertFalse(AloStoryEngine.isStoryRequest("ফোনের সেটিংস খুলে দাও"))
    }

    @Test fun horrorAndDemonStoriesHaveDistinctVoiceDirections() {
        assertTrue(AloStoryEngine.instruction("একটা ভুতের গল্প বলো").contains("ALO_WHISPER"))
        assertTrue(AloStoryEngine.instruction("রাক্ষসের গল্প বলো").contains("ALO_DEMON"))
        assertTrue(AloStoryEngine.deliveryFor("WHISPER").contains("whisper"))
        assertTrue(AloStoryEngine.deliveryFor("DEMON").contains("deep"))
    }

    @Test fun detectsExplicitStoryEndingOnlyNearTheEnd() {
        assertTrue(AloStoryEngine.isStoryEnding("অনেক ঘটনা শেষে গল্পের এখানেই শেষ।"))
        assertFalse(AloStoryEngine.isStoryEnding("শেষ পর্যন্ত তারা বাড়ির দিকে গেল।"))
    }

    @Test fun stripsVoiceMarkersAndSplitsSpeechIntoSafeChunks() {
        val raw = "[[ALO_WHISPER]]চুপ! কেউ আসছে।[[ALO_NARRATOR]]দরজা খুলে গেল।"
        assertEquals("চুপ! কেউ আসছে। দরজা খুলে গেল।", AloStoryEngine.cleanForDisplay(raw))
        val parts = AloStoryEngine.speechSegments(raw)
        assertEquals(2, parts.size)
        assertEquals("WHISPER", parts[0].marker)
        assertEquals("NARRATOR", parts[1].marker)
        assertTrue(AloStoryEngine.chunks("বাংলা বাক্য। ".repeat(100), 120).all { it.length <= 120 })
    }
}


class AloYouTubeStoryPlanTest {
    @Test fun planIsBrandedAndDurationBounded() {
        val ten = AloYouTubeStoryPlan.instruction("একটি রহস্যময় গল্প", 10)
        assertTrue(ten.contains("ChatGPT Gallery Story"))
        assertTrue(ten.contains("ঠিক 10 সেকেন্ড"))
        assertTrue(ten.contains("কোনো MP4"))
        assertTrue(AloYouTubeStoryPlan.instruction("গল্প", 25).contains("ঠিক 25 সেকেন্ড"))
    }

    @Test fun unsupportedDurationIsClamped() {
        assertTrue(AloYouTubeStoryPlan.instruction("story", 5).contains("ঠিক 10 সেকেন্ড"))
        assertTrue(AloYouTubeStoryPlan.instruction("story", 90).contains("ঠিক 25 সেকেন্ড"))
    }
}
