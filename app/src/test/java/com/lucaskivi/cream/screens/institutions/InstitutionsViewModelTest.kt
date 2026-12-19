package com.lucaskivi.cream.screens.institutions

import com.lucaskivi.cream.core.NetworkResult
import com.lucaskivi.cream.core.institution.model.InstitutionWithSyncState
import com.lucaskivi.cream.core.institution.model.InstitutionsLoadState
import com.lucaskivi.cream.core.institution.model.LinkedInstitution
import com.lucaskivi.cream.core.institution.model.TransactionSyncState
import com.lucaskivi.cream.data.repository.institution.InstitutionRepository
import com.lucaskivi.cream.link.model.InstitutionLinkResult
import com.lucaskivi.cream.screens.institutions.components.InstitutionHeaderData
import com.lucaskivi.cream.screens.institutions.components.InstitutionSyncStatus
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
    private val noInstitutions = InstitutionsLoadState.Loaded(emptyList())
    private val uiTransformer: InstitutionsUiTransformer = mockk()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        confirmVerified(
            institutionRepository,
            uiTransformer,
        )
        Dispatchers.resetMain()
    }

    @Nested
    inner class ConfirmDisconnect {

        @Test
        fun `disconnects the institution awaiting confirmation`() {
            // Setup
            stubLoadState(noInstitutions)
            coEvery { institutionRepository.disconnectInstitution("item1") } returns NetworkResult.Success(Unit)
            stubConfirmDisconnect()
            val viewModel = createViewModel()
            viewModel.requestDisconnect(chase.institution)

            // Test
            viewModel.confirmDisconnect()

            // Verify
            assertNull(viewModel.uiState.value.dialog)
            verify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(loadState = noInstitutions, isRefreshing = false)
                uiTransformer.toConfirmDisconnect(chase.institution)
            }
            coVerify { institutionRepository.disconnectInstitution("item1") }
        }

        @Test
        fun `does nothing when no disconnect is awaiting confirmation`() {
            // Setup
            stubLoadState(noInstitutions)
            val viewModel = createViewModel()

            // Test
            viewModel.confirmDisconnect()

            // Verify
            assertNull(viewModel.uiState.value.dialog)
            coVerify(exactly = 0) { institutionRepository.disconnectInstitution(any()) }
            verifyLoadStateShown(noInstitutions)
        }

        @Test
        fun `shows an error dialog when disconnecting fails`() {
            // Setup
            stubLoadState(noInstitutions)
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
            verify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(loadState = noInstitutions, isRefreshing = false)
                uiTransformer.toConfirmDisconnect(chase.institution)
                uiTransformer.toDisconnectFailedMessage(chase.institution)
            }
            coVerify { institutionRepository.disconnectInstitution("item1") }
        }
    }

    @Nested
    inner class DismissDialog {

        @Test
        fun `closes the disconnect confirmation without disconnecting`() {
            // Setup
            stubLoadState(noInstitutions)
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
                uiTransformer.toContent(loadState = noInstitutions, isRefreshing = false)
                uiTransformer.toConfirmDisconnect(chase.institution)
            }
        }

        @Test
        fun `closes the error dialog`() {
            // Setup
            stubLoadState(noInstitutions)
            val viewModel = createViewModel()
            viewModel.onLinkResult(InstitutionLinkResult.Error("The bank is unavailable."))

            // Test
            viewModel.dismissDialog()

            // Verify
            assertNull(viewModel.uiState.value.dialog)
            verifyLoadStateShown(noInstitutions)
        }
    }

    @Nested
    inner class Init {

        @Test
        fun `lists an institution added to the list`() {
            // Setup
            val before = InstitutionsLoadState.Loaded(listOf(chase))
            val after = InstitutionsLoadState.Loaded(listOf(chase, amex))
            val loadStates = MutableStateFlow<InstitutionsLoadState>(before)
            every { institutionRepository.observeInstitutionsWithAccounts() } returns loadStates
            stubUiTransformer()
            val viewModel = createViewModel()
            val expected = loaded(listOf(chase, amex))

            // Test
            loadStates.value = after

            // Verify
            assertEquals(expected, viewModel.uiState.value.content)
            verify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(loadState = before, isRefreshing = false)
                uiTransformer.toContent(loadState = after, isRefreshing = false)
            }
        }

        @Test
        fun `lists every linked institution as transformed`() {
            // Setup
            val loadState = InstitutionsLoadState.Loaded(listOf(chase, amex))
            stubLoadState(loadState)
            val expected = loaded(listOf(chase, amex))

            // Test
            val viewModel = createViewModel()

            // Verify
            assertEquals(expected, viewModel.uiState.value.content)
            assertFalse(viewModel.uiState.value.isRefreshing)
            verifyLoadStateShown(loadState)
        }

        @Test
        fun `shows a failed load as transformed, without refreshing or a dialog`() {
            // Setup
            val loadState = InstitutionsLoadState.Failed(
                cause = RuntimeException("network"),
                institutions = listOf(chase),
            )
            stubLoadState(loadState)
            val expected = content(
                loadState = loadState,
                isRefreshing = false,
            )

            // Test
            val viewModel = createViewModel()

            // Verify
            assertEquals(expected, viewModel.uiState.value.content)
            assertFalse(viewModel.uiState.value.isRefreshing)
            assertNull(viewModel.uiState.value.dialog)
            verifyLoadStateShown(loadState)
        }

        @Test
        fun `shows empty when no institutions are linked`() {
            // Setup
            stubLoadState(noInstitutions)
            val expected = InstitutionsContentData.Empty(isLoadFailed = false)

            // Test
            val viewModel = createViewModel()

            // Verify
            assertEquals(expected, viewModel.uiState.value.content)
            verifyLoadStateShown(noInstitutions)
        }

        @Test
        fun `shows the institutions loading without refreshing while they load`() {
            // Setup
            val loadState = InstitutionsLoadState.Loading(listOf(chase))
            stubLoadState(loadState)
            val expected = loaded(
                institutions = listOf(chase),
                isLoading = true,
            )

            // Test
            val viewModel = createViewModel()

            // Verify
            assertEquals(expected, viewModel.uiState.value.content)
            assertFalse(viewModel.uiState.value.isRefreshing)
            verifyLoadStateShown(loadState)
        }
    }

    @Nested
    inner class LinkInstitution {

        @Test
        fun `disables linking, then opens the link flow with the link token`() = runTest {
            // Setup
            stubLoadState(noInstitutions)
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
            verifyLoadStateShown(noInstitutions)
            coVerify { institutionRepository.createLinkToken() }
        }

        @Test
        fun `stops linking with an error dialog when the link token fails`() {
            // Setup
            stubLoadState(noInstitutions)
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
            verifyLoadStateShown(noInstitutions)
            coVerify { institutionRepository.createLinkToken() }
        }
    }

    @Nested
    inner class OnLinkResult {

        @Test
        fun `completes the link, then stops linking`() {
            // Setup
            stubLoadState(noInstitutions)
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
            verifyLoadStateShown(noInstitutions)
            coVerify {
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
            stubLoadState(noInstitutions)
            coEvery { institutionRepository.createLinkToken() } returns NetworkResult.Success("lt-abc")
            val viewModel = createViewModel()
            viewModel.linkInstitution()
            val expected = InstitutionsDialogData.Error("The bank is unavailable.")

            // Test
            viewModel.onLinkResult(InstitutionLinkResult.Error("The bank is unavailable."))

            // Verify
            assertTrue(viewModel.uiState.value.isLinkEnabled)
            assertEquals(expected, viewModel.uiState.value.dialog)
            verifyLoadStateShown(noInstitutions)
            coVerify { institutionRepository.createLinkToken() }
        }

        @Test
        fun `stops linking with an error dialog when linking fails`() {
            // Setup
            stubLoadState(noInstitutions)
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
            verifyLoadStateShown(noInstitutions)
            coVerify {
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
            stubLoadState(noInstitutions)
            coEvery { institutionRepository.createLinkToken() } returns NetworkResult.Success("lt-abc")
            val viewModel = createViewModel()
            viewModel.linkInstitution()

            // Test
            viewModel.onLinkResult(InstitutionLinkResult.Cancelled)

            // Verify
            assertTrue(viewModel.uiState.value.isLinkEnabled)
            assertNull(viewModel.uiState.value.dialog)
            verifyLoadStateShown(noInstitutions)
            coVerify { institutionRepository.createLinkToken() }
        }
    }

    @Nested
    inner class Refresh {

        @Test
        fun `hides the loading bar while the pull runs, then shows it again if still loading`() {
            // Setup
            val loadState = InstitutionsLoadState.Loading(listOf(chase))
            stubLoadState(loadState)
            val gate = CompletableDeferred<NetworkResult<Unit>>()
            coEvery { institutionRepository.refreshInstitutions() } coAnswers { gate.await() }
            val viewModel = createViewModel()
            val expectedWhilePulling = loaded(
                institutions = listOf(chase),
                isLoading = false,
            )
            val expectedAfterPull = loaded(
                institutions = listOf(chase),
                isLoading = true,
            )

            // Test
            viewModel.refresh()
            val contentWhilePulling = viewModel.uiState.value.content
            gate.complete(NetworkResult.Success(Unit))

            // Verify
            assertEquals(expectedWhilePulling, contentWhilePulling)
            assertEquals(expectedAfterPull, viewModel.uiState.value.content)
            verify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(loadState = loadState, isRefreshing = false)
                uiTransformer.toContent(loadState = loadState, isRefreshing = true)
                uiTransformer.toContent(loadState = loadState, isRefreshing = false)
            }
            coVerify { institutionRepository.refreshInstitutions() }
        }

        @Test
        fun `refreshes the institutions while the pull runs`() {
            // Setup
            stubLoadState(noInstitutions)
            val gate = CompletableDeferred<NetworkResult<Unit>>()
            coEvery { institutionRepository.refreshInstitutions() } coAnswers { gate.await() }
            val viewModel = createViewModel()

            // Test
            viewModel.refresh()
            val isRefreshingWhilePulling = viewModel.uiState.value.isRefreshing
            gate.complete(NetworkResult.Success(Unit))

            // Verify
            assertTrue(isRefreshingWhilePulling)
            assertFalse(viewModel.uiState.value.isRefreshing)
            verify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(loadState = noInstitutions, isRefreshing = false)
                uiTransformer.toContent(loadState = noInstitutions, isRefreshing = true)
                uiTransformer.toContent(loadState = noInstitutions, isRefreshing = false)
            }
            coVerify { institutionRepository.refreshInstitutions() }
        }

        @Test
        fun `shows a load emitted during the pull without the loading bar`() {
            // Setup
            val before = InstitutionsLoadState.Loaded(listOf(chase))
            val during = InstitutionsLoadState.Loading(listOf(chase))
            val loadStates = MutableStateFlow<InstitutionsLoadState>(before)
            every { institutionRepository.observeInstitutionsWithAccounts() } returns loadStates
            stubUiTransformer()
            val gate = CompletableDeferred<NetworkResult<Unit>>()
            coEvery { institutionRepository.refreshInstitutions() } coAnswers { gate.await() }
            val viewModel = createViewModel()
            viewModel.refresh()
            val expected = loaded(
                institutions = listOf(chase),
                isLoading = false,
            )

            // Test
            loadStates.value = during

            // Verify
            assertEquals(expected, viewModel.uiState.value.content)
            assertTrue(viewModel.uiState.value.isRefreshing)
            verify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(loadState = before, isRefreshing = false)
                uiTransformer.toContent(loadState = before, isRefreshing = true)
                uiTransformer.toContent(loadState = during, isRefreshing = true)
            }
            coVerify { institutionRepository.refreshInstitutions() }
        }

        @Test
        fun `shows no dialog when the refresh fails`() {
            // Setup
            stubLoadState(noInstitutions)
            coEvery {
                institutionRepository.refreshInstitutions()
            } returns NetworkResult.Failure(RuntimeException("network"))
            val viewModel = createViewModel()

            // Test
            viewModel.refresh()

            // Verify
            assertNull(viewModel.uiState.value.dialog)
            assertFalse(viewModel.uiState.value.isRefreshing)
            verify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(loadState = noInstitutions, isRefreshing = false)
                uiTransformer.toContent(loadState = noInstitutions, isRefreshing = true)
                uiTransformer.toContent(loadState = noInstitutions, isRefreshing = false)
            }
            coVerify { institutionRepository.refreshInstitutions() }
        }
    }

    @Nested
    inner class RequestDisconnect {

        @Test
        fun `asks to confirm disconnecting the institution`() {
            // Setup
            stubLoadState(noInstitutions)
            stubConfirmDisconnect()
            val viewModel = createViewModel()

            // Test
            viewModel.requestDisconnect(chase.institution)

            // Verify
            assertEquals(confirmDisconnectChase, viewModel.uiState.value.dialog)
            verify {
                institutionRepository.observeInstitutionsWithAccounts()
                uiTransformer.toContent(loadState = noInstitutions, isRefreshing = false)
                uiTransformer.toConfirmDisconnect(chase.institution)
            }
        }
    }

    private fun content(
        loadState: InstitutionsLoadState,
        isRefreshing: Boolean,
    ): InstitutionsContentData =
        when {
            loadState.institutions.isNotEmpty() -> {
                loaded(
                    institutions = loadState.institutions,
                    isLoading = loadState is InstitutionsLoadState.Loading && !isRefreshing,
                )
            }
            loadState is InstitutionsLoadState.Loading -> InstitutionsContentData.Loading
            else -> InstitutionsContentData.Empty(isLoadFailed = loadState is InstitutionsLoadState.Failed)
        }

    private fun createViewModel() =
        InstitutionsViewModel(
            container = InstitutionsContainer(uiTransformer = uiTransformer),
            institutionRepository = institutionRepository,
        )

    private fun institutionWithAccounts(
        itemId: String,
        name: String,
    ): InstitutionWithSyncState =
        InstitutionWithSyncState(
            accounts = emptyList(),
            institution = LinkedInstitution(institutionId = "ins_$itemId", institutionName = name, itemId = itemId),
            syncState = TransactionSyncState.Idle,
        )

    private fun loaded(
        institutions: List<InstitutionWithSyncState>,
        isLoading: Boolean = false,
    ): InstitutionsContentData.Loaded =
        InstitutionsContentData.Loaded(
            isLoading = isLoading,
            items = institutions.map { institutionWithAccounts ->
                val institution = institutionWithAccounts.institution
                val data = InstitutionHeaderData(
                    institution = institution,
                    itemId = institution.itemId,
                    name = institution.institutionName,
                    syncStatus = InstitutionSyncStatus.Idle,
                )
                InstitutionsListItem.Header(data)
            },
        )

    private fun stubConfirmDisconnect() {
        every { uiTransformer.toConfirmDisconnect(chase.institution) } returns confirmDisconnectChase
    }

    private fun stubLoadState(
        loadState: InstitutionsLoadState,
    ) {
        every { institutionRepository.observeInstitutionsWithAccounts() } returns flowOf(loadState)
        stubUiTransformer()
    }

    private fun stubUiTransformer() {
        every { uiTransformer.toContent(loadState = any(), isRefreshing = any()) } answers {
            content(
                loadState = firstArg(),
                isRefreshing = secondArg(),
            )
        }
    }

    private fun verifyLoadStateShown(
        loadState: InstitutionsLoadState,
    ) {
        verify {
            institutionRepository.observeInstitutionsWithAccounts()
            uiTransformer.toContent(loadState = loadState, isRefreshing = false)
        }
    }
}
