package com.reteno.core.fixtures

import androidx.work.WorkManager
import com.reteno.core.data.local.config.DeviceIdentity
import com.reteno.core.data.local.database.manager.RetenoDatabaseManager
import com.reteno.core.data.local.database.manager.RetenoDatabaseManagerAppInbox
import com.reteno.core.data.local.database.manager.RetenoDatabaseManagerDevice
import com.reteno.core.data.local.database.manager.RetenoDatabaseManagerEvents
import com.reteno.core.data.local.database.manager.RetenoDatabaseManagerInAppInteraction
import com.reteno.core.data.local.database.manager.RetenoDatabaseManagerInAppMessages
import com.reteno.core.data.local.database.manager.RetenoDatabaseManagerInteraction
import com.reteno.core.data.local.database.manager.RetenoDatabaseManagerLogEvent
import com.reteno.core.data.local.database.manager.RetenoDatabaseManagerRecomEvents
import com.reteno.core.data.local.database.manager.RetenoDatabaseManagerUser
import com.reteno.core.data.local.database.manager.RetenoDatabaseManagerWrappedLink
import com.reteno.core.data.local.file.FileManager
import com.reteno.core.data.local.model.event.EventsDb
import com.reteno.core.data.local.model.interaction.InteractionRequestDb
import com.reteno.core.data.local.model.logevent.RetenoLogEventDb
import com.reteno.core.data.local.sharedpref.SharedPrefsManager
import com.reteno.core.data.repository.ConfigRepository
import com.reteno.core.di.ActionGraph
import com.reteno.core.di.DatabaseManagers
import com.reteno.core.di.SdkInfrastructure
import com.reteno.core.domain.model.event.LifecycleTrackingOptions
import com.reteno.core.domain.model.logevent.LogLevel
import com.reteno.core.internal.config.SdkConfigurationImpl
import com.reteno.core.internal.lifecycle.LifecycleEventFilter
import com.reteno.core.lifecycle.RetenoActivityHelper
import com.reteno.core.lifecycle.RetenoSessionHandler
import com.reteno.test.workScope
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope

internal class ActionGraphFixture(scope: TestScope, initialized: Boolean = true) {
    val devicesDb = mockk<RetenoDatabaseManagerDevice>(relaxed = true)
    val usersDb = mockk<RetenoDatabaseManagerUser>(relaxed = true)
    val interactionsDb = mockk<RetenoDatabaseManagerInteraction>(relaxed = true)
    val inAppInteractionsDb = mockk<RetenoDatabaseManagerInAppInteraction>(relaxed = true)
    val eventsDb = mockk<RetenoDatabaseManagerEvents>(relaxed = true)
    val inboxDb = mockk<RetenoDatabaseManagerAppInbox>(relaxed = true)
    val inAppDb = mockk<RetenoDatabaseManagerInAppMessages>(relaxed = true)
    val files = mockk<FileManager>(relaxed = true)
    val recomEventsDb = mockk<RetenoDatabaseManagerRecomEvents>(relaxed = true)
    val wrappedLinksDb = mockk<RetenoDatabaseManagerWrappedLink>(relaxed = true)
    val logEventsDb = mockk<RetenoDatabaseManagerLogEvent>(relaxed = true)
    val configRepository = mockk<ConfigRepository>(relaxed = true)
    val workManager = mockk<WorkManager>(relaxed = true)
    val sessionHandler = mockk<RetenoSessionHandler>(relaxed = true)
    val prefs = mockk<SharedPrefsManager>(relaxed = true)
    val restConfig = mockk<DeviceIdentity>(relaxed = true)
    val activityHelper = mockk<RetenoActivityHelper>(relaxed = true)
    val databaseManager = mockk<RetenoDatabaseManager>(relaxed = true)
    val rest = FakeRestClient()
    val deviceId = stubDeviceId()
    val sink = FakeLogSink()
    val savedLogEvents = mutableListOf<RetenoLogEventDb>()
    val remoteLogs: List<Pair<String?, LogLevel>>
        get() = savedLogEvents.map { it.errorMessage to LogLevel.valueOf(it.logLevel.name) }
    val db = DatabaseManagers(
        devicesDb = devicesDb,
        usersDb = usersDb,
        interactionsDb = interactionsDb,
        inAppInteractionsDb = inAppInteractionsDb,
        eventsDb = eventsDb,
        inboxDb = inboxDb,
        inAppMessagesDb = inAppDb,
        recomEventsDb = recomEventsDb,
        wrappedLinksDb = wrappedLinksDb,
        logEventsDb = logEventsDb,
        databaseManager = databaseManager,
        transactions = FakeDatabaseTransactions()
    )
    val infrastructure = mockk<SdkInfrastructure>().also {
        every { it.db } returns db
        every { it.fileManager } returns files
        every { it.configRepository } returns configRepository
        every { it.restClient } returns rest
        every { it.restConfig } returns restConfig
        every { it.prefs } returns prefs
        every { it.activityHelper } returns activityHelper
        every { it.sessionHandler } returns sessionHandler
    }
    val platform = FakeAppPlatform()
    val lifecycleEventFilter = LifecycleEventFilter(LifecycleTrackingOptions.ALL)
    val configuration = SdkConfigurationImpl(lifecycleEventFilter)
    val insertedEvents = mutableListOf<EventsDb>()
    val insertedEventKeys: List<String>
        get() = insertedEvents.flatMap { batch -> batch.eventList.map { it.eventTypeKey } }

    init {
        every { configRepository.getDeviceId() } returns deviceId
        every { restConfig.deviceId } returns deviceId
        every { prefs.getIamBaseUrl() } returns null
        every { eventsDb.insertEvents(capture(insertedEvents)) } returns Unit
        every { logEventsDb.insertLogEvent(any()) } answers { savedLogEvents += firstArg<RetenoLogEventDb>() }
    }

    fun storeInteractionRequests(): MutableList<InteractionRequestDb> {
        val stored = mutableListOf<InteractionRequestDb>()
        every { interactionsDb.insertInteractionRequest(any()) } answers { stored += firstArg<InteractionRequestDb>() }
        every { interactionsDb.getInteractionRequests() } answers { stored.toList() }
        every { interactionsDb.deleteInteractionRequest(any()) } answers { stored.remove(firstArg()) }
        return stored
    }

    val dispatchers = scope.testDispatchers()

    val graph = ActionGraph(
        infrastructure = infrastructure,
        dispatchers = dispatchers,
        logSink = sink,
        scope = scope.workScope().let { work ->
            work + SupervisorJob(work.coroutineContext[Job]) + dispatchers.default
        },
        configuration = configuration,
        environment = platform,
        broadcasts = platform,
        hostUi = platform,
        backgroundWork = platform,
        lifecycleEventFilter = lifecycleEventFilter,
        clock = { 1_000L }
    )
    val initGate = graph.core.initGate.also { if (initialized) it.markInitialized(byUser = true) }
    val sut = graph.actions
}
