package ru.taurlom.tnote.presentation.navigation

import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.launch
import ru.taurlom.tnote.R
import ru.taurlom.tnote.domain.model.SharedText
import ru.taurlom.tnote.presentation.components.BottomNavBar
import ru.taurlom.tnote.presentation.components.BottomNavItem
import ru.taurlom.tnote.presentation.components.SectionsDialog
import ru.taurlom.tnote.presentation.components.SharedListImportDialog
import ru.taurlom.tnote.presentation.components.SharedNoteImportDialog
import ru.taurlom.tnote.presentation.components.SharedTextSaveDialog
import ru.taurlom.tnote.presentation.lock.DocumentsLockOverlay
import ru.taurlom.tnote.presentation.lock.SectionLockViewModel
import ru.taurlom.tnote.presentation.screens.calendar.CalendarScreen
import ru.taurlom.tnote.presentation.screens.calendar.CalendarViewModel
import ru.taurlom.tnote.presentation.screens.categories.ArchiveScreen
import ru.taurlom.tnote.presentation.screens.categories.CategoriesEvent
import ru.taurlom.tnote.presentation.screens.categories.CategoriesScreen
import ru.taurlom.tnote.presentation.screens.categories.CategoriesViewModel
import ru.taurlom.tnote.presentation.screens.categories.ShareFeedback
import ru.taurlom.tnote.presentation.screens.documents.DocumentDetailScreen
import ru.taurlom.tnote.presentation.screens.documents.DocumentsScreen
import ru.taurlom.tnote.presentation.screens.documents.DocumentsViewModel
import ru.taurlom.tnote.presentation.screens.notes.NEW_NOTE_ID
import ru.taurlom.tnote.presentation.screens.notes.NoteDetailScreen
import ru.taurlom.tnote.presentation.screens.notes.NotesEvent
import ru.taurlom.tnote.presentation.screens.notes.NotesFeedback
import ru.taurlom.tnote.presentation.screens.notes.NotesScreen
import ru.taurlom.tnote.presentation.screens.notes.NotesViewModel
import ru.taurlom.tnote.presentation.screens.settings.SettingsScreen
import ru.taurlom.tnote.presentation.screens.settings.SettingsViewModel
import ru.taurlom.tnote.presentation.screens.tasks.TasksScreen
import ru.taurlom.tnote.presentation.update.UpdateViewModel

object Routes {
    const val MAIN = "main"
    const val TASKS = "tasks/{categoryId}"
    const val DOCUMENT_DETAIL = "documentDetail/{documentId}"
    const val NOTE_DETAIL = "noteDetail/{noteId}"
    const val ARCHIVE = "archive"

    fun tasks(categoryId: Long): String = "tasks/$categoryId"
    fun documentDetail(documentId: Long): String = "documentDetail/$documentId"
    fun noteDetail(noteId: Long): String = "noteDetail/$noteId"
}

// Для вложенных экранов остаётся короткий slide+fade.
private val detailEnter: EnterTransition =
    fadeIn(tween(150)) + slideInHorizontally(tween(220)) { it / 6 }
private val detailExit: ExitTransition =
    fadeOut(tween(120)) + slideOutHorizontally(tween(220)) { it / 6 }
private val detailPopEnter: EnterTransition =
    fadeIn(tween(150)) + slideInHorizontally(tween(220)) { -it / 6 }
private val detailPopExit: ExitTransition =
    fadeOut(tween(120)) + slideOutHorizontally(tween(220)) { -it / 6 }

// Главный экран разделов не анимируется: внутри него свитчи раздает
// HorizontalPager, а NavHost трогает только вход/выход drill-down экранов.
private val mainNoEnter: EnterTransition = EnterTransition.None
private val mainNoExit: ExitTransition = ExitTransition.None

/**
 * Навигация приложения: [NavHost] с единственным маршрутом разделов
 * ([MainTabsScreen]) поверх которого кладываются drill-down экраны
 * (список задач, карточка документа).
 *
 * ViewModel всех разделов живут в скоупе активности — данные раздела
 * загружаются один раз и остаются в памяти при любых переключениях и
 * погружениях вглубь.
 *
 * [pendingShareUri] — `.tnote`-файл, переданный в приложение тапом
 * («Открыть в T-Note»): читаем его, показываем диалог подтверждения импорта
 * поверх текущего экрана и гасим интент после обработки.
 *
 * [pendingOpenCalendar] — тап по уведомлению-сводке или кнопка
 * «Календарь» на виджете «Сегодня»: вернуться из drill-down к разделам
 * и открыть «Календарь».
 *
 * [pendingOpenLists] — кнопка «Списки» на виджете «Сегодня»: вернуться
 * из drill-down к разделам и открыть «Списки».
 *
 * [pendingNewNote] — кнопка «Заметка» на виджете «Сегодня»: открыть
 * редактор новой заметки поверх текущего экрана.
 */
@Composable
fun AppNavigation(
    pendingShareUri: Uri? = null,
    onPendingShareUriHandled: () -> Unit = {},
    pendingSharedText: SharedText? = null,
    onPendingSharedTextHandled: () -> Unit = {},
    pendingOpenCalendar: Boolean = false,
    onPendingOpenCalendarHandled: () -> Unit = {},
    pendingOpenLists: Boolean = false,
    onPendingOpenListsHandled: () -> Unit = {},
    pendingNewNote: Boolean = false,
    onPendingNewNoteHandled: () -> Unit = {},
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val resources = LocalResources.current

    val tabViewModelStoreOwner: ViewModelStoreOwner = LocalContext.current
        .viewModelStoreOwnerOrNull()
        ?: error("AppNavigation должен вызываться из Activity (MainActivity)")

    // Создаются все пять ViewModel сразу: каждый раздел подписан на свою
    // Room-выборку и держит её открытой. Первый переход в раздел больше не
    // тратит время на создание ViewModel и запрос к базе.
    val categoriesViewModel: CategoriesViewModel = hiltViewModel(tabViewModelStoreOwner)
    val calendarViewModel: CalendarViewModel = hiltViewModel(tabViewModelStoreOwner)
    val documentsViewModel: DocumentsViewModel = hiltViewModel(tabViewModelStoreOwner)
    val notesViewModel: NotesViewModel = hiltViewModel(tabViewModelStoreOwner)
    val settingsViewModel: SettingsViewModel = hiltViewModel(tabViewModelStoreOwner)

    // Обновления: та же activity-скоуп VM, что у MainActivity — проверка
    // при старте одна на процесс, диалог один на приложение.
    val updateViewModel: UpdateViewModel = hiltViewModel(tabViewModelStoreOwner)

    val categoriesState by categoriesViewModel.uiState.collectAsStateWithLifecycle()
    val notesState by notesViewModel.uiState.collectAsStateWithLifecycle()
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val sectionsDialogOpen by settingsViewModel.sectionsDialogOpen
        .collectAsStateWithLifecycle()

    // Защита раздела «Документы»: состояние одно на activity (та же VM),
    // запирание в фоне делает MainActivity.onStop.
    val sectionLockViewModel: SectionLockViewModel = hiltViewModel(tabViewModelStoreOwner)
    val documentsLocked by sectionLockViewModel.documentsLocked.collectAsStateWithLifecycle()

    // Разделы нижней панели и страниц пейджера: видимость и порядок
    // настраиваются в «Настройках» (SectionsDialog); «Настройки» — всегда в конце.
    val sectionItems = remember(settingsState.visibleSections) {
        BottomNavItem.itemsFor(settingsState.visibleSections)
    }

    // Входящий `.tnote` — заметка или список: формат различаем по первым
    // байтам (магическое поле JSON), дальше файл забирает свой раздел.
    LaunchedEffect(pendingShareUri) {
        if (pendingShareUri != null) {
            if (notesViewModel.isNoteShareFile(pendingShareUri)) {
                notesViewModel.onEvent(NotesEvent.OnReadSharedNote(pendingShareUri))
            } else {
                categoriesViewModel.onEvent(CategoriesEvent.OnReadSharedList(pendingShareUri))
            }
            onPendingShareUriHandled()
        }
    }

    // Текст из «Поделиться» — тем же маршрутом: диалог над любым экраном,
    // интент гасится сразу, повторная доставка не перезапустит флоу.
    LaunchedEffect(pendingSharedText) {
        if (pendingSharedText != null) {
            notesViewModel.onEvent(NotesEvent.OnSharedTextReceived(pendingSharedText))
            onPendingSharedTextHandled()
        }
    }

    // Внешние запросы к разделам (уведомление-сводка и кнопки виджета):
    // возвращаемся из drill-down к разделам (если ушли) и листаем пейджер
    // на нужный раздел. Запрос передаём счётчиком, а не флагом: повторный
    // тап при уже открытом разделе должен сработать снова, а флаг бы
    // «застрял» включённым.
    var openSectionRequest by remember { mutableIntStateOf(0) }
    var openSectionId by remember { mutableStateOf<String?>(null) }

    fun requestSection(id: String) {
        openSectionId = id
        openSectionRequest++
        navController.popBackStack(Routes.MAIN, inclusive = false)
    }

    LaunchedEffect(pendingOpenCalendar) {
        if (pendingOpenCalendar) {
            requestSection(BottomNavItem.Calendar.id)
            onPendingOpenCalendarHandled()
        }
    }

    LaunchedEffect(pendingOpenLists) {
        if (pendingOpenLists) {
            requestSection(BottomNavItem.Categories.id)
            onPendingOpenListsHandled()
        }
    }

    // Кнопка «Заметка» на виджете: тот же экран, что и FAB в «Заметках».
    // launchSingleTop не плодит одинаковые редакторы при повторном тапе,
    // но и не сбрасывает уже открытую заметку из стека.
    LaunchedEffect(pendingNewNote) {
        if (pendingNewNote) {
            navController.navigate(Routes.noteDetail(NEW_NOTE_ID)) {
                launchSingleTop = true
            }
            onPendingNewNoteHandled()
        }
    }

    LaunchedEffect(categoriesState.shareFeedback) {
        when (val feedback = categoriesState.shareFeedback) {
            is ShareFeedback.Imported -> Toast.makeText(
                context,
                resources.getString(R.string.shared_list_added, feedback.listName),
                Toast.LENGTH_SHORT,
            ).show()

            ShareFeedback.Failed -> Toast.makeText(
                context,
                R.string.shared_list_error,
                Toast.LENGTH_LONG,
            ).show()

            null -> return@LaunchedEffect
        }
        categoriesViewModel.onEvent(CategoriesEvent.OnShareFeedbackShown)
    }

    // Тост о сохранении текстового шэра — как у импорта списка.
    LaunchedEffect(notesState.saveFeedback) {
        when (val feedback = notesState.saveFeedback) {
            is NotesFeedback.Saved -> Toast.makeText(
                context,
                resources.getString(R.string.shared_text_added, feedback.noteTitle),
                Toast.LENGTH_SHORT,
            ).show()

            NotesFeedback.Failed -> Toast.makeText(
                context,
                R.string.shared_text_error,
                Toast.LENGTH_LONG,
            ).show()

            NotesFeedback.AttachmentFailed -> Toast.makeText(
                context,
                R.string.shared_attachment_copy_failed,
                Toast.LENGTH_LONG,
            ).show()

            NotesFeedback.ImportFailed -> Toast.makeText(
                context,
                R.string.shared_note_error,
                Toast.LENGTH_LONG,
            ).show()

            null -> return@LaunchedEffect
        }
        notesViewModel.onEvent(NotesEvent.OnSharedTextFeedbackShown)
    }

    NavHost(
        navController = navController,
        startDestination = Routes.MAIN,
        modifier = Modifier.fillMaxSize(),
    ) {
        composable(
            route = Routes.MAIN,
            enterTransition = { mainNoEnter },
            exitTransition = { mainNoExit },
            popEnterTransition = { mainNoEnter },
            popExitTransition = { mainNoExit },
        ) {
            MainTabsScreen(
                items = sectionItems,
                sectionsLoaded = settingsState.sectionsLoaded,
                categoriesViewModel = categoriesViewModel,
                calendarViewModel = calendarViewModel,
                documentsViewModel = documentsViewModel,
                notesViewModel = notesViewModel,
                settingsViewModel = settingsViewModel,
                updateViewModel = updateViewModel,
                documentsLocked = documentsLocked,
                onDocumentsUnlocked = sectionLockViewModel::onUnlocked,
                onCategoryClick = { categoryId ->
                    navController.navigate(Routes.tasks(categoryId))
                },
                onDocumentClick = { documentId ->
                    navController.navigate(Routes.documentDetail(documentId))
                },
                onNoteClick = { noteId ->
                    navController.navigate(Routes.noteDetail(noteId))
                },
                onArchiveClick = {
                    navController.navigate(Routes.ARCHIVE)
                },
                openSectionRequest = openSectionRequest,
                openSectionId = openSectionId,
            )
        }

        composable(
            route = Routes.TASKS,
            arguments = listOf(navArgument("categoryId") { type = NavType.LongType }),
            enterTransition = { detailEnter },
            exitTransition = { detailExit },
            popEnterTransition = { detailPopEnter },
            popExitTransition = { detailPopExit },
        ) { backStackEntry ->
            val categoryId = backStackEntry.arguments?.getLong("categoryId")
            if (categoryId != null) {
                TasksScreen(
                    categoryId = categoryId,
                    onBackClick = { navController.popBackStack() },
                )
            } else {
                // Аргумент обязателен в маршруте: вместо пустого экрана откатываемся назад.
                LaunchedEffect(Unit) { navController.popBackStack() }
            }
        }
        composable(
            route = Routes.DOCUMENT_DETAIL,
            arguments = listOf(navArgument("documentId") { type = NavType.LongType }),
            enterTransition = { detailEnter },
            exitTransition = { detailExit },
            popEnterTransition = { detailPopEnter },
            popExitTransition = { detailPopExit },
        ) { backStackEntry ->
            if (backStackEntry.arguments?.getLong("documentId") != null) {
                // Карточка документа под тем же замком, что и раздел:
                // иначе её можно было бы открыть из под защищённого списка
                // после возврата из фона.
                if (documentsLocked) {
                    DocumentsLockOverlay(onUnlocked = sectionLockViewModel::onUnlocked)
                } else {
                    DocumentDetailScreen(
                        onBackClick = { navController.popBackStack() },
                    )
                }
            } else {
                LaunchedEffect(Unit) { navController.popBackStack() }
            }
        }
        composable(
            route = Routes.ARCHIVE,
            enterTransition = { detailEnter },
            exitTransition = { detailExit },
            popEnterTransition = { detailPopEnter },
            popExitTransition = { detailPopExit },
        ) {
            ArchiveScreen(
                onBackClick = { navController.popBackStack() },
            )
        }
        composable(
            route = Routes.NOTE_DETAIL,
            arguments = listOf(navArgument("noteId") { type = NavType.LongType }),
            enterTransition = { detailEnter },
            exitTransition = { detailExit },
            popEnterTransition = { detailPopEnter },
            popExitTransition = { detailPopExit },
        ) { backStackEntry ->
            if (backStackEntry.arguments?.getLong("noteId") != null) {
                NoteDetailScreen(
                    onBackClick = { navController.popBackStack() },
                )
            } else {
                LaunchedEffect(Unit) { navController.popBackStack() }
            }
        }
    }

    // Диалог импорта — поверх NavHost: файл могут открыть из любого экрана.
    categoriesState.incomingShare?.let { shared ->
        SharedListImportDialog(
            shared = shared,
            onConfirm = {
                categoriesViewModel.onEvent(CategoriesEvent.OnConfirmImportSharedList)
            },
            onDismiss = {
                categoriesViewModel.onEvent(CategoriesEvent.OnDismissImportSharedList)
            },
        )
    }

    // Диалог сохранения текста — по той же причине: «Поделиться» приходит
    // поверх любого экрана приложения.
    notesState.incomingSharedText?.let { shared ->
        SharedTextSaveDialog(
            shared = shared,
            onConfirm = {
                notesViewModel.onEvent(NotesEvent.OnConfirmSaveSharedText)
            },
            onDismiss = {
                notesViewModel.onEvent(NotesEvent.OnDismissSaveSharedText)
            },
        )
    }

    // Диалог импорта заметки из `.tnote`-файла — поверх NavHost по тем же
    // причинам, что и диалог списка.
    notesState.incomingSharedNote?.let { shared ->
        SharedNoteImportDialog(
            shared = shared,
            onConfirm = {
                notesViewModel.onEvent(NotesEvent.OnConfirmImportSharedNote)
            },
            onDismiss = {
                notesViewModel.onEvent(NotesEvent.OnDismissImportSharedNote)
            },
        )
    }

    // «Настройка разделов» — тоже поверх NavHost: при скрытии раздела
    // пейджер перестраивает страницы, и диалог внутри SettingsScreen
    // закрывался бы вместе с пересозданной страницей.
    if (sectionsDialogOpen) {
        SectionsDialog(
            visibleSections = settingsState.visibleSections,
            onDismiss = settingsViewModel::closeSectionsDialog,
            onApply = settingsViewModel::updateSections,
        )
    }
}

/**
 * Пять разделов в [HorizontalPager]: переключение свайпом ведёт страницу
 * за пальцем, тап по бару доезжает плавно (animateScrollToPage).
 *
 * Все страницы держим в композиции (beyondViewportPageCount): скролл
 * списков не теряется при переключениях, а навигация больше не участвует
 * в перелистывании разделов — стек остаётся плоским.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MainTabsScreen(
    items: List<BottomNavItem>,
    sectionsLoaded: Boolean,
    categoriesViewModel: CategoriesViewModel,
    calendarViewModel: CalendarViewModel,
    documentsViewModel: DocumentsViewModel,
    notesViewModel: NotesViewModel,
    settingsViewModel: SettingsViewModel,
    updateViewModel: UpdateViewModel,
    documentsLocked: Boolean,
    onDocumentsUnlocked: () -> Unit,
    onCategoryClick: (Long) -> Unit,
    onDocumentClick: (Long) -> Unit,
    onNoteClick: (Long) -> Unit,
    onArchiveClick: () -> Unit,
    openSectionRequest: Int = 0,
    openSectionId: String? = null,
) {
    // Запасной путь импорта: выбор .tnote-файла вручную — мессенджеры не
    // всегда отдают наш MIME при «Открыть с помощью». Ланчер живёт здесь, а
    // не в разделе: обработка результата (диалог подтверждения) тоже
    // AppNavigation. Кнопка импорта — только в разделе «Списки».
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        uri?.let { categoriesViewModel.onEvent(CategoriesEvent.OnReadSharedList(it)) }
    }
    val onImportLists = { importLauncher.launch(arrayOf("*/*")) }

    // Порядок разделов ещё не приехал из DataStore — показываем пустой фон
    // (поверх всё равно сплэш). Без этого пейджер на кадр стартует с
    // порядка по умолчанию, «запоминает» его текущим — и первый раздел
    // пользователя не открывается после загрузки настроек.
    if (!sectionsLoaded) {
        Box(modifier = Modifier.fillMaxSize())
        return
    }

    // Страница не проставляется в маршруте: раздел — состояние экрана
    // разделов, а не стек навигации. rememberPagerState переживает
    // уход в drill-down и возврат через SavedStateRegistry навигации.
    val pagerState = rememberPagerState(pageCount = { items.size })
    val scrollScope = rememberCoroutineScope()

    // Пейджер держит номер страницы, а вставка/удаление раздела сдвигает
    // номера: без отслеживания id «текущий раздел» под диалогом настройки
    // менялся сам (стоял на «Настройках» — оказался на «Документах»).
    var currentItemId by remember { mutableStateOf(items.first().id) }
    LaunchedEffect(pagerState.currentPage) {
        items.getOrNull(pagerState.currentPage)?.let { currentItemId = it.id }
    }
    LaunchedEffect(items) {
        val target = items.indexOfFirst { it.id == currentItemId }
        if (target >= 0 && pagerState.currentPage != target) {
            pagerState.scrollToPage(target)
        }
    }

    // Внешний запрос (уведомление-сводка или кнопка виджета): плавно
    // доезжаем до раздела, как при тапе по нижней панели. Раздел может быть
    // скрыт пользователем — тогда тихо остаёмся на текущем: настраивать
    // видимость из уведомления или виджета нельзя.
    LaunchedEffect(openSectionRequest, openSectionId) {
        if (openSectionRequest > 0 && openSectionId != null) {
            val target = items.indexOfFirst { it.id == openSectionId }
            if (target >= 0 && pagerState.currentPage != target) {
                scrollScope.launch { pagerState.animateScrollToPage(target) }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f),
            // Держим все страницы живыми: 5 разделов, цена небольшая,
            // зато скролл и локальное состояние списков не сбрасываются.
            beyondViewportPageCount = items.size - 1,
            // Жёсткие границы страницы без «щелей» между разделами.
            pageSpacing = 0.dp,
        ) { page ->
            when (items[page]) {
                BottomNavItem.Categories -> CategoriesScreen(
                    onCategoryClick = onCategoryClick,
                    showBrandHeader = page == 0,
                    onImportLists = onImportLists,
                    onArchiveClick = onArchiveClick,
                    viewModel = categoriesViewModel,
                )

                BottomNavItem.Calendar -> CalendarScreen(
                    showBrandHeader = page == 0,
                    viewModel = calendarViewModel,
                )

                BottomNavItem.Documents -> if (documentsLocked) {
                    // Замок вместо содержимого; подтверждение — только
                    // по кнопке на заглушке, чтобы раздел можно было
                    // пролистать мимо.
                    DocumentsLockOverlay(onUnlocked = onDocumentsUnlocked)
                } else {
                    DocumentsScreen(
                        onDocumentClick = onDocumentClick,
                        showBrandHeader = page == 0,
                        viewModel = documentsViewModel,
                    )
                }

                BottomNavItem.Notes -> NotesScreen(
                    onNoteClick = onNoteClick,
                    showBrandHeader = page == 0,
                    viewModel = notesViewModel,
                )

                BottomNavItem.Settings -> SettingsScreen(
                    viewModel = settingsViewModel,
                    updateViewModel = updateViewModel,
                )
            }
        }

        BottomNavBar(
            items = items,
            selectedItem = items.getOrNull(pagerState.currentPage),
            onItemSelected = { item ->
                scrollScope.launch { pagerState.animateScrollToPage(items.indexOf(item)) }
            },
        )
    }
}

/**
 * Достаёт [ViewModelStoreOwner] из контекста: Compose может отдать обёртку
 * вроде ContextThemeWrapper, а нужен именно Activity.
 */
private tailrec fun Context.viewModelStoreOwnerOrNull(): ViewModelStoreOwner? = when (this) {
    is ViewModelStoreOwner -> this
    is ContextWrapper -> baseContext.viewModelStoreOwnerOrNull()
    else -> null
}
