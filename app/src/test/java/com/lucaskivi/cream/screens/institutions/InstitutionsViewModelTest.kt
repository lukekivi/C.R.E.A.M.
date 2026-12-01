package com.lucaskivi.cream.screens.institutions

import com.lucaskivi.cream.core.NetworkResult
import com.lucaskivi.cream.core.institution.model.LinkedInstitution
import com.lucaskivi.cream.core.institution.model.LinkedInstitutionWithAccounts
import com.lucaskivi.cream.data.repository.institution.InstitutionRepository
import com.lucaskivi.cream.link.model.InstitutionLinkResult
import com.lucaskivi.cream.screens.institutions.components.InstitutionHeaderData
import com.lucaskivi.cream.screens.institutions.components.InstitutionsContentData
import com.lucaskivi.cream.screens.institutions.components.InstitutionsDialogData
import com.lucaskivi.cream.screens.institutions.components.InstitutionsListItem
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class InstitutionsViewModelTest {

    private val amex = institutionWithAccounts(itemId = "item2", name = "Amex")
    private val chase = institutionWithAccounts(itemId = "item1", name = "Chase")
    private val confirmDisconnectChase = InstitutionsDialogData.ConfirmDisconnect(
        institution = chase.institution,
        institutionName = "Chase",
    )
    private val institutionRepository: InstitutionRepository = mockk()
    private val uiTransformer: InstitutionsUiTransformer = mockk()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        confirmVerified(institutionRepository, uiTransformer)
        Dispatchers.resetMain()
    }

    @Nested
    inner class ConfirmDisconnect {

        @Test
        fun `disconnects the institution awaiting confirmation`() {
            // Setup
            stubInstitutions(emptyList())
            coEvery { institutionRepository.disconnectInstitution("item1") } returns NetworkResult.Success(Unit)
            stubConfirmDisconnect()
            val viewModel = createViewModel()
            viewModel.requestDisconnect(chase.institution)

            // Test
            viewModel.confirmDisconnect()

            // Verify
            assertNull(viewModel.uiState.value.dialog)
            coVerify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(emptyList())
                uiTransformer.toConfirmDisconnect(chase.institution)
                institutionRepository.disconnectInstitution("item1")
            }
        }

        @Test
        fun `does nothing when no disconnect is awaiting confirmation`() {
            // Setup
            stubInstitutions(emptyList())
            val viewModel = createViewModel()

            // Test
            viewModel.confirmDisconnect()

            // Verify
            assertNull(viewModel.uiState.value.dialog)
            coVerify(exactly = 0) { institutionRepository.disconnectInstitution(any()) }
            verify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(emptyList())
                uiTransformer.toContent(emptyList())
            }
        }

        @Test
        fun `shows an error dialog when disconnecting fails`() {
            // Setup
            stubInstitutions(emptyList())
            coEvery {
                institutionRepository.disconnectInstitution("item1")
            } returns NetworkResult.Failure(RuntimeException("network"))
            stubConfirmDisconnect()
            every { uiTransformer.toDisconnectFailedMessage(chase.institution) } returns "Couldn't disconnect Chase."
            val viewModel = createViewModel()
            viewModel.requestDisconnect(chase.institution)
            val expected = InstitutionsDialogData.Error("Couldn't disconnect Chase.")

            // Test
            viewModel.confirmDisconnect()

            // Verify
            assertEquals(expected, viewModel.uiState.value.dialog)
            coVerify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(emptyList())
                uiTransformer.toConfirmDisconnect(chase.institution)
                institutionRepository.disconnectInstitution("item1")
                uiTransformer.toDisconnectFailedMessage(chase.institution)
            }
        }
    }

    @Nested
    inner class DismissDialog {

        @Test
        fun `closes the disconnect confirmation without disconnecting`() {
            // Setup
            stubInstitutions(emptyList())
            stubConfirmDisconnect()
            val viewModel = createViewModel()
            viewModel.requestDisconnect(chase.institution)

            // Test
            viewModel.dismissDialog()

            // Verify
            assertNull(viewModel.uiState.value.dialog)
            coVerify(exactly = 0) { institutionRepository.disconnectInstitution(any()) }
            verify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(emptyList())
                uiTransformer.toConfirmDisconnect(chase.institution)
            }
        }

        @Test
        fun `closes the error dialog`() {
            // Setup
            stubInstitutions(emptyList())
            val viewModel = createViewModel()
            viewModel.onLinkResult(InstitutionLinkResult.Error("The bank is unavailable."))

            // Test
            viewModel.dismissDialog()

            // Verify
            assertNull(viewModel.uiState.value.dialog)
            verify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(emptyList())
                uiTransformer.toContent(emptyList())
            }
        }
    }

    @Nested
    inner class Init {

        @Test
        fun `lists an institution added to the list`() {
            // Setup
            val institutions = MutableStateFlow(listOf(chase))
            every { institutionRepository.observeInstitutionsWithAccounts() } returns institutions
            stubContent()
            val viewModel = createViewModel()
            val expected = loaded(listOf(chase, amex))

            // Test
            institutions.value = listOf(chase, amex)

            // Verify
            assertEquals(expected, viewModel.uiState.value.content)
            verify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(listOf(chase))
                uiTransformer.toContent(listOf(chase, amex))
            }
        }

        @Test
        fun `lists every linked institution as transformed`() {
            // Setup
            stubInstitutions(listOf(chase, amex))
            val expected = loaded(listOf(chase, amex))

            // Test
            val viewModel = createViewModel()

            // Verify
            assertEquals(expected, viewModel.uiState.value.content)
            verify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(listOf(chase, amex))
            }
        }

        @Test
        fun `shows empty when no institutions are linked`() {
            // Setup
            stubInstitutions(emptyList())

            // Test
            val viewModel = createViewModel()

            // Verify
            assertEquals(InstitutionsContentData.Empty, viewModel.uiState.value.content)
            verify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(emptyList())
            }
        }
    }

    @Nested
    inner class LinkInstitution {

        @Test
        fun `disables linking, then opens the link flow with the link token`() = runTest {
            // Setup
            stubInstitutions(emptyList())
            coEvery { institutionRepository.createLinkToken() } returns NetworkResult.Success("lt-abc")
            val viewModel = createViewModel()
            val expected = InstitutionsEvent.OpenLink("lt-abc")

            // Test
            viewModel.linkInstitution()
            val event = viewModel.events.first()

            // Verify
            assertEquals(expected, event)
            assertFalse(viewModel.uiState.value.isLinkEnabled)
            assertNull(viewModel.uiState.value.dialog)
            coVerify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(emptyList())
                institutionRepository.createLinkToken()
            }
        }

        @Test
        fun `stops linking with an error dialog when the link token fails`() {
            // Setup
            stubInstitutions(emptyList())
            coEvery {
                institutionRepository.createLinkToken()
            } returns NetworkResult.Failure(RuntimeException("network"))
            val viewModel = createViewModel()
            val expected = InstitutionsDialogData.Error("Couldn't start linking. Please try again.")

            // Test
            viewModel.linkInstitution()

            // Verify
            assertEquals(expected, viewModel.uiState.value.dialog)
            assertTrue(viewModel.uiState.value.isLinkEnabled)
            coVerify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(emptyList())
                institutionRepository.createLinkToken()
            }
        }
    }

    @Nested
    inner class OnLinkResult {

        @Test
        fun `completes the link, then stops linking`() {
            // Setup
            stubInstitutions(emptyList())
            val gate = CompletableDeferred<NetworkResult<Unit>>()
            coEvery { institutionRepository.createLinkToken() } returns NetworkResult.Success("lt-abc")
            coEvery {
                institutionRepository.linkInstitution(
                    publicToken = "pt",
                    institutionId = "ins_3",
                    institutionName = "Chase",
                )
            } coAnswers { gate.await() }
            val viewModel = createViewModel()
            viewModel.linkInstitution()
            val result = InstitutionLinkResult.Success(
                institutionId = "ins_3",
                institutionName = "Chase",
                publicToken = "pt",
            )

            // Test
            viewModel.onLinkResult(result)
            val isLinkEnabledWhileCompleting = viewModel.uiState.value.isLinkEnabled
            gate.complete(NetworkResult.Success(Unit))

            // Verify
            assertFalse(isLinkEnabledWhileCompleting)
            assertTrue(viewModel.uiState.value.isLinkEnabled)
            assertNull(viewModel.uiState.value.dialog)
            coVerify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(emptyList())
                institutionRepository.createLinkToken()
                institutionRepository.linkInstitution(
                    publicToken = "pt",
                    institutionId = "ins_3",
                    institutionName = "Chase",
                )
            }
        }

        @Test
        fun `stops linking and shows the link flow's message on error`() {
            // Setup
            stubInstitutions(emptyList())
            coEvery { institutionRepository.createLinkToken() } returns NetworkResult.Success("lt-abc")
            val viewModel = createViewModel()
            viewModel.linkInstitution()
            val expected = InstitutionsDialogData.Error("The bank is unavailable.")

            // Test
            viewModel.onLinkResult(InstitutionLinkResult.Error("The bank is unavailable."))

            // Verify
            assertTrue(viewModel.uiState.value.isLinkEnabled)
            assertEquals(expected, viewModel.uiState.value.dialog)
            coVerify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(emptyList())
                institutionRepository.createLinkToken()
            }
        }

        @Test
        fun `stops linking with an error dialog when linking fails`() {
            // Setup
            stubInstitutions(emptyList())
            coEvery {
                institutionRepository.linkInstitution(
                    publicToken = "pt",
                    institutionId = "ins_3",
                    institutionName = "Chase",
                )
            } returns NetworkResult.Failure(RuntimeException("exchange failed"))
            val viewModel = createViewModel()
            val result = InstitutionLinkResult.Success(
                institutionId = "ins_3",
                institutionName = "Chase",
                publicToken = "pt",
            )
            val expected = InstitutionsDialogData.Error("Couldn't link the institution. Please try again.")

            // Test
            viewModel.onLinkResult(result)

            // Verify
            assertTrue(viewModel.uiState.value.isLinkEnabled)
            assertEquals(expected, viewModel.uiState.value.dialog)
            coVerify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(emptyList())
                institutionRepository.linkInstitution(
                    publicToken = "pt",
                    institutionId = "ins_3",
                    institutionName = "Chase",
                )
            }
        }

        @Test
        fun `stops linking without a dialog when cancelled`() {
            // Setup
            stubInstitutions(emptyList())
            coEvery { institutionRepository.createLinkToken() } returns NetworkResult.Success("lt-abc")
            val viewModel = createViewModel()
            viewModel.linkInstitution()

            // Test
            viewModel.onLinkResult(InstitutionLinkResult.Cancelled)

            // Verify
            assertTrue(viewModel.uiState.value.isLinkEnabled)
            assertNull(viewModel.uiState.value.dialog)
            coVerify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(emptyList())
                institutionRepository.createLinkToken()
            }
        }
    }

    @Nested
    inner class Refresh {

        @Test
        fun `refreshes then syncs every institution`() {
            // Setup
            stubInstitutions(listOf(chase, amex))
            val refreshGate = CompletableDeferred<NetworkResult<Unit>>()
            coEvery { institutionRepository.refreshInstitutions() } coAnswers { refreshGate.await() }
            val syncedItemIds = mutableListOf<String>()
            coEvery { institutionRepository.syncTransactions(any()) } coAnswers {
                syncedItemIds += firstArg<String>()
                NetworkResult.Success(Unit)
            }
            val viewModel = createViewModel()

            // Test
            viewModel.refresh()
            val isRefreshingWhileRefreshing = viewModel.uiState.value.isRefreshing
            val syncedWhileRefreshing = syncedItemIds.toList()
            refreshGate.complete(NetworkResult.Success(Unit))

            // Verify
            assertTrue(isRefreshingWhileRefreshing)
            assertTrue(syncedWhileRefreshing.isEmpty())
            assertFalse(viewModel.uiState.value.isRefreshing)
            assertNull(viewModel.uiState.value.dialog)
            coVerify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(listOf(chase, amex))
                institutionRepository.refreshInstitutions()
                institutionRepository.observeInstitutionsWithAccounts()
                institutionRepository.syncTransactions("item1")
                institutionRepository.syncTransactions("item2")
            }
        }

        @Test
        fun `shows one error dialog and still syncs the others when a sync fails`() {
            // Setup
            stubInstitutions(listOf(chase, amex))
            coEvery { institutionRepository.refreshInstitutions() } returns NetworkResult.Success(Unit)
            coEvery {
                institutionRepository.syncTransactions("item1")
            } returns NetworkResult.Failure(RuntimeException("sync error"))
            coEvery { institutionRepository.syncTransactions("item2") } returns NetworkResult.Success(Unit)
            val viewModel = createViewModel()
            val expected = InstitutionsDialogData.Error("Couldn't sync transactions for some institutions.")

            // Test
            viewModel.refresh()

            // Verify
            assertFalse(viewModel.uiState.value.isRefreshing)
            assertEquals(expected, viewModel.uiState.value.dialog)
            coVerify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(listOf(chase, amex))
                institutionRepository.refreshInstitutions()
                institutionRepository.observeInstitutionsWithAccounts()
                institutionRepository.syncTransactions("item1")
                institutionRepository.syncTransactions("item2")
            }
        }

        @Test
        fun `stops with an error dialog and doesn't sync when the refresh fails`() {
            // Setup
            stubInstitutions(listOf(chase))
            coEvery {
                institutionRepository.refreshInstitutions()
            } returns NetworkResult.Failure(RuntimeException("network"))
            val viewModel = createViewModel()
            val expected = InstitutionsDialogData.Error("Couldn't refresh your institutions.")

            // Test
            viewModel.refresh()

            // Verify
            assertFalse(viewModel.uiState.value.isRefreshing)
            assertEquals(expected, viewModel.uiState.value.dialog)
            coVerify(exactly = 0) { institutionRepository.syncTransactions(any()) }
            coVerify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(listOf(chase))
                institutionRepository.refreshInstitutions()
            }
        }
    }

    @Nested
    inner class RequestDisconnect {

        @Test
        fun `asks to confirm disconnecting the institution`() {
            // Setup
            stubInstitutions(emptyList())
            stubConfirmDisconnect()
            val viewModel = createViewModel()

            // Test
            viewModel.requestDisconnect(chase.institution)

            // Verify
            assertEquals(confirmDisconnectChase, viewModel.uiState.value.dialog)
            verify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(emptyList())
                uiTransformer.toConfirmDisconnect(chase.institution)
            }
        }
    }

    private fun content(
        institutions: List<LinkedInstitutionWithAccounts>,
    ): InstitutionsContentData =
        if (institutions.isEmpty()) {
            InstitutionsContentData.Empty
        } else {
            loaded(institutions)
        }

    private fun createViewModel() =
        InstitutionsViewModel(
            institutionRepository = institutionRepository,
            uiTransformer = uiTransformer,
        )

    private fun institutionWithAccounts(
        itemId: String,
        name: String,
    ): LinkedInstitutionWithAccounts =
        LinkedInstitutionWithAccounts(
            accounts = emptyList(),
            institution = LinkedInstitution(institutionId = "ins_$itemId", institutionName = name, itemId = itemId),
        )

    private fun loaded(
        institutions: List<LinkedInstitutionWithAccounts>,
    ): InstitutionsContentData.Loaded =
        InstitutionsContentData.Loaded(
            institutions.map { institutionWithAccounts ->
                val institution = institutionWithAccounts.institution
                val data = InstitutionHeaderData(
                    institution = institution,
                    itemId = institution.itemId,
                    name = institution.institutionName,
                )
                InstitutionsListItem.Header(data)
            },
        )

    private fun stubConfirmDisconnect() {
        every { uiTransformer.toConfirmDisconnect(chase.institution) } returns confirmDisconnectChase
    }

    private fun stubContent() {
        every { uiTransformer.toContent(any()) } answers { content(firstArg()) }
    }

    private fun stubInstitutions(
        institutions: List<LinkedInstitutionWithAccounts>,
    ) {
        every { institutionRepository.observeInstitutionsWithAccounts() } returns flowOf(institutions)
        stubContent()
    }
}
