package com.seatatthetable.app

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import com.seatatthetable.app.core.data.FakeCommunityRepository
import com.seatatthetable.app.core.data.FakeRepository
import com.seatatthetable.app.core.data.RequestStatus
import javax.inject.Inject
import org.junit.Test



@HiltAndroidTest
class MainFlowsTest {
    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    // The same demo data the app uses in this test, to check what the screens did.
    @Inject lateinit var app: FakeRepository
    @Inject lateinit var community: FakeCommunityRepository

    @Before
    fun inject() = hilt.inject()

    // ---------- helpers ----------

    private fun count(text: String, substring: Boolean = false) =
        compose.onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().size

    /** Wait (max 5 s) until some node shows this text. */
    private fun waitForText(text: String, substring: Boolean = false) {
        compose.waitUntil(5_000) { count(text, substring) > 0 }
    }

    private fun signInAs(name: String) {
        waitForText("Try a demo account")
        compose.onNodeWithText(name).performClick()
        waitForText("Iftars")
    }

    private fun openTab(label: String) {
        compose.onAllNodes(hasText(label) and hasClickAction()).onFirst().performClick()
        compose.waitForIdle()
    }

    /** Go back (max 3 times) until the bottom bar shows. */
    private fun backToTabs() {
        repeat(3) {
            if (compose.onAllNodes(hasText("Profile") and hasClickAction()).fetchSemanticsNodes().isNotEmpty()) return
            compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
            compose.waitForIdle()
        }
    }

    private fun signOut() {
        backToTabs()
        openTab("Profile")
        waitForText("Sign out")
        compose.onNodeWithText("Sign out").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        waitForText("Try a demo account")
    }

    private fun clickText(text: String): SemanticsNodeInteraction {
        waitForText(text)
        val node = compose.onAllNodes(hasText(text) and hasClickAction()).onFirst()
        node.performScrollTo().performClick()
        return node
    }

    /** Scroll whichever lazy list holds this text until it shows (lazy items off screen are not composed yet). */
    private fun scrollListsTo(text: String) {
        val lists = compose.onAllNodes(hasScrollToNodeAction()).fetchSemanticsNodes().size
        for (i in 0 until lists) {
            runCatching { compose.onAllNodes(hasScrollToNodeAction())[i].performScrollToNode(hasText(text)) }
            if (count(text) > 0) return
        }
    }

    private fun field(label: String) = compose.onNode(hasText(label) and hasSetTextAction())

    // ---------- tests ----------

    @Test
    fun guestAsksForSeatAndSeesWaiting() {
        signInAs("Aisha")
        // Open the Al-Noor iftar (open to everyone, many seats).
        waitForText("Al-Noor Community Iftar")
        compose.onAllNodes(hasText("Al-Noor Community Iftar") and hasClickAction()).onFirst().performClick()
        waitForText("Ask for a seat")
        field("Say salaam to your host (optional)").performScrollTo().performTextInput("Salaam, I would love to join.")
        compose.onNodeWithText("Send request").performScrollTo().performClick()
        waitForText("Your request")
        waitForText("Waiting for host")
        waitForText("Salaam, I would love to join.", substring = true)
        assertTrue(app.requests.value.any { it.guestId == "u-aisha" && it.status == RequestStatus.PENDING && it.message == "Salaam, I would love to join." })
    }

    @Test
    fun hostPostsNewIftar() {
        signInAs("The Rahman family")
        compose.onNodeWithContentDescription("Offer seats").performClick()
        waitForText("Offer iftar seats")
        field("Area (everyone sees this)").performScrollTo().performTextReplacement("Maple Heights")
        // The address starts filled from the host's last iftar, so replace it.
        field("Exact address (only accepted guests see this)").performScrollTo().performTextReplacement("5 Maple Road")
        compose.onNodeWithText("Post seats").performScrollTo().assertIsEnabled().performClick()
        // Back on the list: the new iftar shows with its area.
        waitForText("Maple Heights")
        assertTrue(app.seats.value.any { it.hostId == "u-rahman" && it.area == "Maple Heights" && it.address == "5 Maple Road" })
    }

    @Test
    fun hostAcceptsPendingRequest() {
        signInAs("The Rahman family")
        openTab("Requests")
        waitForText("Omar", substring = true)
        waitForText("Waiting for host")
        compose.onNodeWithContentDescription("Accept Omar").performScrollTo().performClick()
        waitForText("Accepted")
        compose.onNodeWithText("Waiting for host").assertDoesNotExist()
        assertEquals(RequestStatus.ACCEPTED, app.requests.value.first { it.id == "r1" }.status) // Omar's request
    }

    @Test
    fun carpoolRequestIsAcceptedByDriver() {
        signInAs("Aisha")
        openTab("Prayers")
        waitForText("Al-Noor Community Masjid")
        compose.onAllNodes(hasText("Al-Noor Community Masjid") and hasClickAction()).onFirst().performClick()
        clickText("Ask for a seat")
        waitForText("Send request")
        field("Say salaam (optional)").performTextInput("Salaam, can I ride with you?")
        compose.onAllNodes(hasText("Send request") and hasClickAction()).onFirst().performClick()
        waitForText("Waiting for driver")

        signOut()
        signInAs("The Rahman family")
        openTab("Prayers")
        waitForText("Al-Noor Community Masjid")
        compose.onAllNodes(hasText("Al-Noor Community Masjid") and hasClickAction()).onFirst().performClick()
        waitForText("Aisha", substring = true)
        // Omar also asked for this ride, so press the button for Aisha's request.
        compose.onNodeWithContentDescription("Accept Aisha").performScrollTo().performClick()
        waitForText("Accepted")
        compose.waitUntil(5_000) {
            community.rideRequests.value.any { it.carpoolId == "c1" && it.riderId == "u-aisha" && it.status == RequestStatus.ACCEPTED }
        }
    }

    @Test
    fun createProfileNeedsAdultTick() {
        waitForText("Try a demo account")
        field("Email").performTextInput("newcomer@example.com")
        compose.onNodeWithText("Continue").performClick()
        waitForText("Set up your profile")
        field("Your name (or family name)").performTextInput("Newcomer")
        compose.onNodeWithText("I'm looking for an iftar").performScrollTo().performClick()
        compose.onNode(hasText("Downtown") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithText("Create profile").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("I am 18 or older").performScrollTo().performClick()
        compose.onNodeWithText("Create profile").performScrollTo().assertIsEnabled()
    }

    @Test
    fun guestJoinsWaitlistOnFullIftar() {
        signInAs("Aisha")
        clickText("Tomorrow")
        // The Rahman family's small iftar tomorrow is full.
        scrollListsTo("Full: waitlist open")
        clickText("Full: waitlist open")
        waitForText("This iftar is full")
        field("Allergies or food needs (optional)").performScrollTo().performTextInput("No peanuts")
        compose.onNodeWithText("Join the waitlist").performScrollTo().performClick()
        waitForText("On the waitlist")
        waitForText("You're next on the waitlist", substring = true)
        assertTrue(app.requests.value.any { it.seatId == "s6" && it.guestId == "u-aisha" && it.status == RequestStatus.WAITLISTED && it.foodNeeds == "No peanuts" })
    }

    @Test
    fun moreFiltersShowOnlyMatchingTables() {
        signInAs("Aisha")
        scrollListsTo("More filters")
        compose.onNodeWithText("More filters").performClick()
        clickText("Somali")
        clickText("Show 1 iftar")
        waitForText("More filters (1)")
        waitForText("1 open iftar near you")
    }

    @Test
    fun iftarCountdownShowsOnTheList() {
        signInAs("Aisha")
        waitForText("in Downtown", substring = true)
        waitForText("Sunset time. Check with your mosque.")
    }
}
