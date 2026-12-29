package com.winlator;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.PictureInPictureParams;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.compose.ui.platform.ComposeView;
import androidx.drawerlayout.widget.DrawerLayout;
import com.winlator.core.MmkvPreferences;

import com.winlator.alsaserver.ALSAClient;
import com.winlator.container.AudioDrivers;
import com.winlator.container.Container;
import com.winlator.container.ContainerManager;
import com.winlator.container.DXWrappers;
import com.winlator.container.GraphicsDrivers;
import com.winlator.container.Shortcut;
import com.winlator.contentdialog.ActiveWindowsDialog;
import com.winlator.contentdialog.AudioDriverConfigDialog;
import com.winlator.contentdialog.ContentDialog;
import com.winlator.contentdialog.ComposeConfirmDialog;
import com.winlator.contentdialog.DXVKConfigDialog;
import com.winlator.contentdialog.DebugDialog;
import com.winlator.contentdialog.TurnipConfigDialog;
import com.winlator.contentdialog.VKD3DConfigDialog;
import com.winlator.contentdialog.VirGLConfigDialog;
import com.winlator.contentdialog.WineD3DConfigDialog;
import com.winlator.core.AppUtils;
import com.winlator.core.ContainerLaunchDialog;
import com.winlator.core.DefaultVersion;
import com.winlator.core.DependencyInstallBridge;
import com.winlator.core.EnvVars;
import com.winlator.core.FileUtils;
import com.winlator.core.GeneralComponents;
import com.winlator.core.KeyValueSet;
import com.winlator.core.LocaleHelper;
import com.winlator.core.PreloaderDialog;
import com.winlator.core.ProcessHelper;
import com.winlator.core.StringUtils;
import com.winlator.core.TarCompressorUtils;
import com.winlator.core.Win32AppWorkarounds;
import com.winlator.core.WineInfo;
import com.winlator.core.WineInstaller;
import com.winlator.core.WineRegistryEditor;
import com.winlator.core.WineStartMenuCreator;
import com.winlator.core.WineThemeManager;
import com.winlator.core.WineUtils;
import com.winlator.deck.DeckControlsHost;
import com.winlator.inputcontrols.ControlsProfile;
import com.winlator.inputcontrols.ExternalController;
import com.winlator.inputcontrols.InputControlsManager;
import com.winlator.math.Mathf;
import com.winlator.renderer.VulkanRenderer;
import com.winlator.renderer.effects.CRTEffect;
import com.winlator.renderer.effects.ColorEffect;
import com.winlator.renderer.effects.FXAAEffect;
import com.winlator.services.ForegroundService;
import com.winlator.widget.FrameRating;
import com.winlator.widget.InputControlsView;
import com.winlator.widget.MagnifierView;
import com.winlator.widget.ResumeOrbView;
import com.winlator.widget.TouchpadView;
import com.winlator.widget.XServerSurfaceView;
import com.winlator.winhandler.TaskManagerDialog;
import com.winlator.winhandler.WinHandler;
import com.winlator.xconnector.UnixSocketConfig;
import com.winlator.xenvironment.RootFS;
import com.winlator.xenvironment.XEnvironment;
import com.winlator.xenvironment.components.ALSAServerComponent;
import com.winlator.xenvironment.components.GuestProgramLauncherComponent;
import com.winlator.xenvironment.components.NetworkInfoUpdateComponent;
import com.winlator.xenvironment.components.PulseAudioComponent;
import com.winlator.xenvironment.components.SysVSharedMemoryComponent;
import com.winlator.xenvironment.components.VirGLRendererComponent;
import com.winlator.xenvironment.components.VortekRendererComponent;
import com.winlator.xenvironment.components.XServerComponent;
import com.winlator.xserver.Atom;
import com.winlator.xserver.Property;
import com.winlator.xserver.ScreenInfo;
import com.winlator.xserver.Window;
import com.winlator.xserver.WindowManager;
import com.winlator.xserver.XServer;
import com.winlator.ui.XServerDrawerFrameGenHandler;
import com.winlator.ui.XServerDrawerHudHandler;
import com.winlator.ui.XServerDrawerInputControlsHandler;
import com.winlator.ui.XServerDrawerMenuKt;
import com.winlator.ui.XServerDrawerRevealController;
import com.winlator.ui.XServerDrawerScreenEffectHandler;
import com.winlator.renderer.lsfg.LosslessScaling;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;

public class XServerDisplayActivity extends AppCompatActivity {
    private XServerSurfaceView xServerView;
    private InputControlsView inputControlsView;
    private DeckControlsHost deckControls;
    private TouchpadView touchpadView;
    private XEnvironment environment;
    private DrawerLayout drawerLayout;
    private ComposeView drawerComposeView;
    private XServerDrawerRevealController drawerRevealController;
    private Container container;
    private XServer xServer;
    private InputControlsManager inputControlsManager;
    private RootFS rootFS;
    private FrameRating frameRating;
    private Runnable editInputControlsCallback;
    private Shortcut shortcut;
    private String[] graphicsDriver = {GraphicsDrivers.DEFAULT_VULKAN_DRIVER, GraphicsDrivers.DEFAULT_OPENGL_DRIVER};
    private String audioDriver = Container.DEFAULT_AUDIO_DRIVER;
    private String dxwrapper = Container.DEFAULT_DXWRAPPER;
    private ScreenInfo screenInfo = new ScreenInfo(Container.DEFAULT_SCREEN_SIZE);
    private int fpsLimit = 0;
    private KeyValueSet[] dxwrapperConfig;
    private KeyValueSet[] graphicsDriverConfig = {new KeyValueSet(), new KeyValueSet()};
    private KeyValueSet audioDriverConfig;
    private String wincomponents;
    private WineInfo wineInfo;
    private final EnvVars envVars = new EnvVars();
    private EnvVars overrideEnvVars;
    private ClipboardManager clipboardManager;
    private SharedPreferences preferences;
    private final WinHandler winHandler = new WinHandler(this);
    private float globalCursorSpeed = 1.0f;
    private boolean capturePointerOnExternalMouse = true;
    private MagnifierView magnifierView;
    private DebugDialog debugDialog;
    public int frameRatingWindowId = -1;
    private String lastRendererName = "Vulkan";
    private String lastGpuName = null;
    private boolean effectiveShowFPS = false;
    private Win32AppWorkarounds win32AppWorkarounds;
    private String screenEffectProfile;
    private View pausedOverlay;
    private ResumeOrbView resumeOrb;
    private boolean sessionSuspended = false;
    private static final int FRAME_GEN_DEFAULT_MULTIPLIER = 2;
    private static final int FRAME_GEN_DEFAULT_FLOW_SCALE = 70;
    private String bootExePath;
    private String bootExeArgs;
    private boolean isDependencyInstall = false;
    private volatile int dependencyExitStatus = 0;
    private Handler installStatusTimerHandler;
    private Runnable installStatusTimerRunnable;
    private long installStatusStartTime;
    private ContainerLaunchDialog containerLaunchDialog;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        AppUtils.setActivityTheme(this);
        super.onCreate(savedInstanceState);
        AppUtils.hideSystemUI(this);
        AppUtils.keepScreenOn(this);
        setContentView(R.layout.xserver_display_activity);
        ForegroundService.startSession(this);

        isDependencyInstall = getIntent().getBooleanExtra("is_dependency_installer", false);
        bootExePath = getIntent().getStringExtra("boot_exe");
        bootExeArgs = getIntent().getStringExtra("boot_exe_args");

        final PreloaderDialog preloaderDialog = new PreloaderDialog(this);
        containerLaunchDialog = new ContainerLaunchDialog(this);
        preferences = MmkvPreferences.getDefault();
        boolean useAndroidClipboardOnWine = preferences.getBoolean("use_android_clipboard_on_wine", false);
        clipboardManager = useAndroidClipboardOnWine ? (ClipboardManager)getSystemService(CLIPBOARD_SERVICE) : null;

        drawerLayout = findViewById(R.id.DrawerLayout);
        drawerLayout.setOnApplyWindowInsetsListener((view, windowInsets) -> windowInsets.replaceSystemWindowInsets(0, 0, 0, 0));
        drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED);

        pausedOverlay = findViewById(R.id.FLPausedOverlay);
        pausedOverlay.setOnClickListener((v) -> resumeSession());
        resumeOrb = findViewById(R.id.ResumeOrb);

        drawerComposeView = findViewById(R.id.DrawerComposeView);
        ProcessHelper.removeAllDebugCallbacks();
        boolean enableLogs = preferences.getBoolean("enable_wine_debug", false) || preferences.getInt("box64_logs", 0) >= 1;
        if (enableLogs) ProcessHelper.addDebugCallback(debugDialog = new DebugDialog(this));
        drawerRevealController = XServerDrawerMenuKt.setupXServerDrawerComposeView(
            drawerComposeView,
            enableLogs,
            this::handleDrawerAction,
            new XServerDrawerInputControlsHandler() {
                @Override
                public List<String> getProfiles() {
                    ArrayList<ControlsProfile> profiles = inputControlsManager.getProfiles(true);
                    ArrayList<String> profileItems = new ArrayList<>();
                    profileItems.add("-- " + getString(R.string.disabled) + " --");
                    for (ControlsProfile profile : profiles) profileItems.add(profile.getName());
                    return profileItems;
                }

                @Override
                public int getSelectedProfileIndex() {
                    ArrayList<ControlsProfile> profiles = inputControlsManager.getProfiles(true);
                    ControlsProfile currentProfile = inputControlsView.getProfile();
                    int selectedPosition = 0;
                    for (int i = 0; i < profiles.size(); i++) {
                        if (profiles.get(i) == currentProfile) {
                            selectedPosition = i + 1;
                            break;
                        }
                    }
                    return selectedPosition;
                }

                @Override
                public boolean isRelativeMouseMovement() {
                    return xServer.isRelativeMouseMovement();
                }

                @Override
                public boolean isMoveCursorToTouchpoint() {
                    return touchpadView.isMoveCursorToTouchpoint();
                }

                @Override
                public boolean isShowTouchscreenControls() {
                    return inputControlsView.isShowTouchscreenControls();
                }

                @Override
                public boolean isSimTouchScreen() {
                    return touchpadView.isSimTouchScreen();
                }

                @Override
                public void onProfileSelected(int index) {
                    if (index > 0) showInputControls(inputControlsManager.getProfiles(true).get(index - 1));
                    else hideInputControls();
                }

                @Override
                public void onRelativeMouseMovementChanged(boolean enabled) {
                    xServer.setRelativeMouseMovement(enabled);
                }

                @Override
                public void onMoveCursorToTouchpointChanged(boolean enabled) {
                    touchpadView.setMoveCursorToTouchpoint(enabled);
                }

                @Override
                public void onShowTouchscreenControlsChanged(boolean enabled) {
                    inputControlsView.setShowTouchscreenControls(enabled);
                }

                @Override
                public void onSimTouchScreenChanged(boolean enabled) {
                    touchpadView.setSimTouchScreen(enabled);
                }

                @Override
                public void onSettingsClick() {
                    openInputControlsSettings();
                }
            },
            new XServerDrawerScreenEffectHandler() {
                @Override
                public List<String> getProfiles() {
                    LinkedHashSet<String> profiles = new LinkedHashSet<>(preferences.getStringSet("screen_effect_profiles", new LinkedHashSet<>()));
                    ArrayList<String> items = new ArrayList<>();
                    items.add("-- " + getString(R.string.select_profile) + " --");
                    for (String profile : profiles) items.add(profile.split(":")[0]);
                    return items;
                }

                @Override
                public int getSelectedProfileIndex() {
                    LinkedHashSet<String> profiles = new LinkedHashSet<>(preferences.getStringSet("screen_effect_profiles", new LinkedHashSet<>()));
                    int position = 1;
                    for (String profile : profiles) {
                        if (profile.split(":")[0].equals(screenEffectProfile)) return position;
                        position++;
                    }
                    return 0;
                }

                @Override
                public float getBrightness() {
                    ColorEffect effect = xServerView.getRenderer().effectComposer.getEffect(ColorEffect.class);
                    return effect != null ? effect.getBrightness() * 100.0f : 0.0f;
                }

                @Override
                public float getContrast() {
                    ColorEffect effect = xServerView.getRenderer().effectComposer.getEffect(ColorEffect.class);
                    return effect != null ? effect.getContrast() * 100.0f : 0.0f;
                }

                @Override
                public float getGamma() {
                    ColorEffect effect = xServerView.getRenderer().effectComposer.getEffect(ColorEffect.class);
                    return effect != null ? effect.getGamma() : 1.0f;
                }

                @Override
                public boolean isFXAAEnabled() {
                    return xServerView.getRenderer().effectComposer.getEffect(FXAAEffect.class) != null;
                }

                @Override
                public boolean isCRTShaderEnabled() {
                    return xServerView.getRenderer().effectComposer.getEffect(CRTEffect.class) != null;
                }

                @Override
                public void onProfileSelected(int index) {
                    List<String> names = getScreenEffectProfileNames();
                    screenEffectProfile = index > 0 && index <= names.size() ? names.get(index - 1) : null;
                    if (screenEffectProfile != null) loadScreenEffectProfile(screenEffectProfile);
                    else resetScreenEffects();
                    drawerRevealController.notifyScreenEffectChanged();
                }

                @Override
                public void onBrightnessChanged(float value) {
                    setScreenEffectColor(value, null, null);
                    saveScreenEffectProfile();
                }

                @Override
                public void onContrastChanged(float value) {
                    setScreenEffectColor(null, value, null);
                    saveScreenEffectProfile();
                }

                @Override
                public void onGammaChanged(float value) {
                    setScreenEffectColor(null, null, value);
                    saveScreenEffectProfile();
                }

                @Override
                public void onFXAAChanged(boolean enabled) {
                    setScreenEffectFXAA(enabled);
                    saveScreenEffectProfile();
                }

                @Override
                public void onCRTShaderChanged(boolean enabled) {
                    setScreenEffectCRT(enabled);
                    saveScreenEffectProfile();
                }

                @Override
                public void onAddProfileClick() {
                    ContentDialog.prompt(XServerDisplayActivity.this, R.string.profile_name, null, (name) -> {
                        addScreenEffectProfile(name);
                        drawerRevealController.notifyScreenEffectChanged();
                    });
                }

                @Override
                public void onRemoveProfileClick() {
                    if (screenEffectProfile == null) {
                        AppUtils.showToast(XServerDisplayActivity.this, R.string.no_profile_selected);
                        return;
                    }
                    ComposeConfirmDialog.show(XServerDisplayActivity.this, R.string.do_you_want_to_remove_this_profile, () -> {
                        removeScreenEffectProfile(screenEffectProfile);
                        drawerRevealController.notifyScreenEffectChanged();
                    });
                }

                @Override
                public void onResetClick() {
                    resetScreenEffects();
                    saveScreenEffectProfile();
                    drawerRevealController.notifyScreenEffectChanged();
                }
            },
            new XServerDrawerFrameGenHandler() {
                @Override
                public boolean isAvailable() {
                    return LosslessScaling.isInstalled(XServerDisplayActivity.this);
                }

                @Override
                public boolean isEnabled() {
                    return preferences.getBoolean("frame_generation_enabled", false);
                }

                @Override
                public int getTargetRate() {
                    return preferences.getInt("frame_generation_target_rate", 0);
                }

                @Override
                public int getMultiplier() {
                    return preferences.getInt("frame_generation_multiplier", FRAME_GEN_DEFAULT_MULTIPLIER);
                }

                @Override
                public int getFlowScale() {
                    return preferences.getInt("frame_generation_flow_scale", FRAME_GEN_DEFAULT_FLOW_SCALE);
                }

                @Override
                public void onEnabledChanged(boolean enabled) {
                    preferences.edit().putBoolean("frame_generation_enabled", enabled).apply();
                    applyFrameGeneration();
                }

                @Override
                public void onTargetRateChanged(int value) {
                    preferences.edit().putInt("frame_generation_target_rate", value).apply();
                    applyFrameGenMode();
                    applyFrameGenDisplayMode();
                }

                @Override
                public void onMultiplierChanged(int value) {
                    preferences.edit().putInt("frame_generation_multiplier", value).apply();
                    applyFrameGenMode();
                    applyFrameGenDisplayMode();
                }

                @Override
                public void onFlowScaleChanged(int value) {
                    preferences.edit().putInt("frame_generation_flow_scale", value).apply();
                    applyFrameGenMode();
                }
            },
            new XServerDrawerHudHandler() {
                @Override
                public boolean isEnabled() {
                    return effectiveShowFPS;
                }

                @Override
                public float getScale() {
                    return frameRating != null ? frameRating.getHudScale() : 1.0f;
                }

                @Override
                public float getAlpha() {
                    return frameRating != null ? frameRating.getHudAlpha() : 1.0f;
                }

                @Override
                public boolean isElementEnabled(int index) {
                    return frameRating != null && frameRating.isElementEnabled(index);
                }

                @Override
                public void onEnabledChanged(boolean enabled) {
                    if (frameRating == null) {
                        frameRating = new FrameRating(XServerDisplayActivity.this);
                        frameRating.loadPersistedElements();
                        frameRating.setVisibility(View.GONE);
                        ((FrameLayout) findViewById(R.id.FLXServerDisplay)).addView(frameRating);
                    }
                    frameRating.setVisibility(enabled ? View.VISIBLE : View.GONE);
                    effectiveShowFPS = enabled;
                    preferences.edit().putBoolean("fps_monitor_enabled", enabled).apply();
                    if (enabled) syncFrameRatingWithExistingWindows();
                }

                @Override
                public void onScaleChanged(float value) {
                    if (frameRating != null) frameRating.setHudScale(value);
                }

                @Override
                public void onAlphaChanged(float value) {
                    if (frameRating != null) frameRating.setHudAlpha(value);
                }

                @Override
                public void onElementChanged(int index, boolean enabled) {
                    if (frameRating != null) {
                        frameRating.toggleElement(index, enabled);
                        frameRating.persistHudPreferences();
                    }
                }
            },
            () -> {
                drawerLayout.closeDrawers();
                return kotlin.Unit.INSTANCE;
            }
        );
        rootFS = RootFS.find(this);

        if (!isGenerateWineprefix()) {
            ContainerManager containerManager = new ContainerManager(this);
            container = containerManager.getContainerById(getIntent().getIntExtra("container_id", 0));
            containerManager.activateContainer(container);

            boolean wineprefixNeedsUpdate = container.getExtra("wineprefixNeedsUpdate").equals("t");
            if (wineprefixNeedsUpdate) {
                preloaderDialog.show(R.string.updating_system_files);
                WineUtils.updateWineprefix(this, (status) -> {
                    if (status == 0) {
                        container.putExtra("wineprefixNeedsUpdate", null);
                        container.putExtra("wincomponents", null);
                        container.saveData();
                        AppUtils.restartActivity(this);
                    }
                    else finish();
                });
                return;
            }

            win32AppWorkarounds = new Win32AppWorkarounds(this);

            String wineVersion = container.getWineVersion();
            wineInfo = WineInfo.fromIdentifier(this, wineVersion);

            if (wineInfo != WineInfo.MAIN_WINE_INFO) rootFS.setWinePath(wineInfo.path);

            String shortcutPath = getIntent().getStringExtra("shortcut_path");
            if (shortcutPath != null && !shortcutPath.isEmpty()) shortcut = new Shortcut(container, new File(shortcutPath));

            String graphicsDriver = container.getGraphicsDriver();
            audioDriver = container.getAudioDriver();
            String dxwrapper = container.getDXWrapper();
            wincomponents = container.getWinComponents();
            String dxwrapperConfig = container.getDXWrapperConfig();
            String graphicsDriverConfig = container.getGraphicsDriverConfig();
            audioDriverConfig = new KeyValueSet(container.getAudioDriverConfig());
            screenInfo = resolveScreenInfo(container.getScreenSize());
            fpsLimit = parseFpsLimit(container.getExtra("fpsLimit", Container.DEFAULT_FPS_LIMIT));

            if (shortcut != null) {
                graphicsDriver = shortcut.getExtra("graphicsDriver", container.getGraphicsDriver());
                audioDriver = shortcut.getExtra("audioDriver", container.getAudioDriver());
                dxwrapper = shortcut.getExtra("dxwrapper", container.getDXWrapper());
                wincomponents = shortcut.getExtra("wincomponents", container.getWinComponents());
                dxwrapperConfig = shortcut.getExtra("dxwrapperConfig", container.getDXWrapperConfig());
                graphicsDriverConfig = shortcut.getExtra("graphicsDriverConfig", container.getGraphicsDriverConfig());
                audioDriverConfig = new KeyValueSet(shortcut.getExtra("audioDriverConfig", container.getAudioDriverConfig()));
                screenInfo = resolveScreenInfo(shortcut.getExtra("screenSize", container.getScreenSize()));
                fpsLimit = parseFpsLimit(shortcut.getExtra("fpsLimit", container.getExtra("fpsLimit", Container.DEFAULT_FPS_LIMIT)));

                String dinputMapperType = shortcut.getExtra("dinputMapperType");
                if (!dinputMapperType.isEmpty()) winHandler.gamepadHandler.setDInputMapperType(Byte.parseByte(dinputMapperType));

                win32AppWorkarounds.applyStartupWorkarounds(!shortcut.wmClass.isEmpty() ? shortcut.wmClass : shortcut.path);
            }
            else {
                Intent intent = getIntent();
                if (intent.hasExtra("exec_path")) win32AppWorkarounds.applyStartupWorkarounds(FileUtils.getName(intent.getStringExtra("exec_path")));
            }

            this.graphicsDriver = GraphicsDrivers.parseIdentifiers(graphicsDriver);
            this.graphicsDriverConfig = GraphicsDrivers.parseConfigs(graphicsDriver, graphicsDriverConfig);
            this.dxwrapper = DXWrappers.parseIdentifier(dxwrapper);
            this.dxwrapperConfig = DXWrappers.parseConfigs(dxwrapper, dxwrapperConfig);
        }

        containerLaunchDialog.show(
            getString(R.string.starting_up),
            shortcut != null ? shortcut.name : getString(R.string.preloader_default_name),
            container != null ? container.getName() : "",
            container,
            shortcut
        );

        inputControlsManager = new InputControlsManager(this);
        xServer = new XServer(this, screenInfo);
        xServer.setWinHandler(winHandler);
        final boolean[] flags = {false, shortcut != null || getIntent().hasExtra("exec_path")};
        xServer.windowManager.addOnWindowModificationListener(new WindowManager.OnWindowModificationListener() {
            @Override
            public void onFramePresented(Window window, WindowManager.FrameSource source, int serial) {
                if (shouldRecordFpsFrame(window, source)) {
                    frameRating.recordGameFrame(source == WindowManager.FrameSource.PRESENT, serial);
                }
            }

            @Override
            public void onMapWindow(Window window) {
                if (!flags[0] && window.isRenderable() && !window.getClassName().isEmpty()) {
                    updateCursorVisibility();
                    containerLaunchDialog.closeOnUiThread();
                    flags[0] = true;
                }

                if (flags[1] && window.attributes.isViewable() && window.isDesktopWindow()) {
                    window.attributes.setViewable(false);
                    if (window.attributes.isEnabled()) window.disableAllDescendants();
                }

                if (win32AppWorkarounds != null) win32AppWorkarounds.applyWindowWorkarounds(window);
                changeFrameRatingVisibility(window, true);
            }

            @Override
            public void onUnmapWindow(Window window) {
                changeFrameRatingVisibility(window, false);
            }

            @Override
            public void onModifyWindowProperty(Window window, Property property) {
                if (property == null) return;
                String propName = property.nameAsString();
                if (propName.contains("_MESA_DRV_ENGINE_NAME") || propName.contains("_MESA_DRV_RENDERER") ||
                    propName.contains("_UTIL_LAYER") || propName.contains("_MESA_DRV_GPU_NAME")) {
                    syncFrameRatingWithExistingWindows();
                }
            }
        });

        setupUI();

        Executors.newSingleThreadExecutor().execute(() -> {
            if (!isGenerateWineprefix()) {
                setupWineSystemFiles();
                extractGraphicsDriverFiles();
                changeWineAudioDriver();
            }
            setupXEnvironment();
        });
    }

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.setSystemLocale(newBase));
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == MainActivity.EDIT_INPUT_CONTROLS_REQUEST_CODE && resultCode == Activity.RESULT_OK) {
            if (editInputControlsCallback != null) {
                editInputControlsCallback.run();
                editInputControlsCallback = null;
            }
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);

        if (hasFocus) {
            if (capturePointerOnExternalMouse) {
                // Captured events are delivered to the focused view.
                View captureView = inputControlsView.getVisibility() == View.VISIBLE ? inputControlsView : touchpadView;
                if (captureView.requestFocus()) captureView.requestPointerCapture();
            }

            if (winHandler != null && clipboardManager != null && clipboardManager.hasPrimaryClip()) {
                ClipData primaryClip = clipboardManager.getPrimaryClip();
                if (primaryClip != null && primaryClip.getItemCount() > 0) {
                    winHandler.setClipboardData(primaryClip.getItemAt(0).getText().toString());
                }
            }

            applyFrameGenDisplayMode();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (environment != null) {
            xServerView.onResume();
            if (sessionSuspended) showPausedOverlay();
            else environment.onResume();
        }
        ForegroundService.onResumeSession(this);
        applyFrameGenDisplayMode();
    }

    @Override
    public void onPause() {
        ForegroundService.onPauseSession(this);
        super.onPause();
        if (environment != null && !isInPictureInPictureMode()) {
            environment.onPause();
            xServerView.onPause();
            sessionSuspended = true;
        }
    }

    private void pauseSession() {
        if (environment == null || sessionSuspended) return;
        sessionSuspended = true;
        environment.onPause();
        xServerView.onPause();
        showPausedOverlay();
    }

    private void resumeSession() {
        sessionSuspended = false;
        if (environment != null) environment.onResume();
        hidePausedOverlay();
    }

    private void showPausedOverlay() {
        if (pausedOverlay == null || resumeOrb == null) return;
        resumeOrb.setRingProgress(0f);
        resumeOrb.setScaleX(0f);
        resumeOrb.setScaleY(0f);
        pausedOverlay.setVisibility(View.VISIBLE);
        resumeOrb.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(380)
            .setInterpolator(new PathInterpolator(0.3f, 1.5f, 0.4f, 1f))
            .start();
        resumeOrb.startGlint();
    }

    private void hidePausedOverlay() {
        if (pausedOverlay == null || resumeOrb == null) return;
        animateRing(0f, 1f, 110);
        resumeOrb.animate()
            .scaleX(0f)
            .scaleY(0f)
            .setDuration(220)
            .setInterpolator(new AccelerateInterpolator())
            .withEndAction(() -> {
                resumeOrb.stopGlint();
                pausedOverlay.setVisibility(View.GONE);
            })
            .start();
    }

    private void animateRing(float from, float to, long duration) {
        ValueAnimator animator = ValueAnimator.ofFloat(from, to);
        animator.setDuration(duration);
        animator.addUpdateListener((a) -> resumeOrb.setRingProgress((float)a.getAnimatedValue()));
        animator.start();
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        ForegroundService.setPipMode(isInPictureInPictureMode);
    }

    @Override
    protected void onDestroy() {
        winHandler.stop();
        stopInstallStatusTimer();
        if (environment != null) environment.stopEnvironmentComponents();
        ForegroundService.stopSession(this);
        if (isDependencyInstall) {
            DependencyInstallBridge.INSTANCE.complete(dependencyExitStatus);
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (environment != null) {
            if (!drawerLayout.isDrawerOpen(GravityCompat.START)) {
                drawerLayout.openDrawer(GravityCompat.START);
            }
            else drawerLayout.closeDrawers();
        }
    }

    private void handleDrawerAction(int itemId) {
        final VulkanRenderer renderer = xServerView.getRenderer();
        switch (itemId) {
            case R.id.menu_item_keyboard:
                AppUtils.showKeyboard(this);
                drawerLayout.closeDrawers();
                break;
            case R.id.menu_item_toggle_fullscreen:
                renderer.toggleFullscreen();
                drawerLayout.closeDrawers();
                break;
            case R.id.menu_item_task_manager:
                (new TaskManagerDialog(this)).show();
                drawerLayout.closeDrawers();
                break;
            case R.id.menu_item_active_windows:
                (new ActiveWindowsDialog(this)).show();
                drawerLayout.closeDrawers();
                break;
            case R.id.menu_item_magnifier:
                if (magnifierView == null) {
                    final FrameLayout container = findViewById(R.id.FLXServerDisplay);
                    magnifierView = new MagnifierView(this);
                    magnifierView.setZoomButtonCallback((value) -> {
                        renderer.setMagnifierZoom(Mathf.clamp(renderer.getMagnifierZoom() + value, 1.0f, 3.0f));
                        magnifierView.setZoomValue(renderer.getMagnifierZoom());
                    });
                    magnifierView.setZoomValue(renderer.getMagnifierZoom());
                    magnifierView.setHideButtonCallback(() -> {
                        container.removeView(magnifierView);
                        magnifierView = null;
                    });
                    container.addView(magnifierView);
                }
                drawerLayout.closeDrawers();
                break;
            case R.id.menu_item_pip_mode:
                PictureInPictureParams pipParams = (new PictureInPictureParams.Builder())
                    .setAspectRatio(screenInfo.aspectRatio())
                    .build();
                enterPictureInPictureMode(pipParams);
                drawerLayout.closeDrawers();
                break;
            case R.id.menu_item_logs:
                debugDialog.show();
                drawerLayout.closeDrawers();
                break;
            case R.id.menu_item_touchpad_help:
                showTouchpadHelpDialog();
                break;
            case R.id.menu_item_pause:
                pauseSession();
                drawerLayout.closeDrawers();
                break;
            case R.id.menu_item_exit:
                exit();
                break;
        }
    }

    public SharedPreferences getPreferences() {
        return preferences;
    }

    private void exit() {
        winHandler.stop();
        if (environment != null) environment.stopEnvironmentComponents();

        if (isDependencyInstall) {
            finish();
            return;
        }

        Intent intent = getIntent();
        if (intent.hasExtra("exec_path")) {
            AppUtils.RestartApplicationOptions options = new AppUtils.RestartApplicationOptions();
            options.containerId = container.id;
            options.startPath = FileUtils.getDirname(intent.getStringExtra("exec_path"));
            AppUtils.restartApplication(this, options);
        }
        else AppUtils.restartApplication(this);
        ForegroundService.stopSession(this);
    }

    private void startInstallStatusTimer() {
        installStatusStartTime = System.currentTimeMillis();
        installStatusTimerHandler = new Handler(Looper.getMainLooper());
        installStatusTimerRunnable = new Runnable() {
            @Override
            public void run() {
                String status = DependencyInstallBridge.getStatus();
                if (status == null || status.isEmpty()) {
                    stopInstallStatusTimer();
                    return;
                }
                int percent = DependencyInstallBridge.getProgress();
                if (percent >= 0) {
                    containerLaunchDialog.updateInstallProgressOnUiThread(
                            status,
                            DependencyInstallBridge.getAction(),
                            percent);
                    installStatusTimerHandler.postDelayed(this, 400);
                } else {
                    long elapsedSeconds = (System.currentTimeMillis() - installStatusStartTime) / 1000;
                    containerLaunchDialog.updateInstallStatusOnUiThread(status, elapsedSeconds);
                    installStatusTimerHandler.postDelayed(this, 1000);
                }
            }
        };
        installStatusTimerHandler.post(installStatusTimerRunnable);
    }

    private void stopInstallStatusTimer() {
        if (installStatusTimerHandler != null && installStatusTimerRunnable != null) {
            installStatusTimerHandler.removeCallbacks(installStatusTimerRunnable);
            installStatusTimerHandler = null;
            installStatusTimerRunnable = null;
        }
    }

    private void setupWineSystemFiles() {
        String appVersion = String.valueOf(AppUtils.getVersionCode(this));
        String rfsVersion = String.valueOf(rootFS.getVersion());
        boolean containerDataChanged = false;

        boolean wineprefixWasUpdated = WineUtils.isWineprefixWasUpdated(container);
        if (!container.getExtra("appVersion").equals(appVersion) || !container.getExtra("rfsVersion").equals(rfsVersion) || wineprefixWasUpdated) {
            applyGeneralPatches(container);
            container.putExtra("appVersion", appVersion);
            container.putExtra("rfsVersion", rfsVersion);
            containerDataChanged = true;
        }

        if (verifyUserRegistry()) containerDataChanged = true;
        if (extractDXWrapperFiles()) containerDataChanged = true;

        if (!wincomponents.equals(container.getExtra("wincomponents"))) {
            extractWinComponentFiles();
            container.putExtra("wincomponents", wincomponents);
            containerDataChanged = true;
        }

        String desktopTheme = container.getDesktopTheme();
        if (!(desktopTheme+","+xServer.screenInfo).equals(container.getExtra("desktopTheme"))) {
            WineThemeManager.apply(this, new WineThemeManager.ThemeInfo(desktopTheme), xServer.screenInfo);
            container.putExtra("desktopTheme", desktopTheme+","+xServer.screenInfo);
            containerDataChanged = true;
        }

        WineStartMenuCreator.create(this, container);
        WineUtils.createDosdevicesSymlinks(container, true);

        String startupSelection = String.valueOf(container.getStartupSelection());
        if (!startupSelection.equals(container.getExtra("startupSelection")) || wineprefixWasUpdated) {
            WineUtils.changeServicesStatus(container, container.getStartupSelection());
            container.putExtra("startupSelection", startupSelection);
            containerDataChanged = true;
        }

        boolean openAndroidBrowserFromWine = preferences.getBoolean("open_android_browser_from_wine", true);
        String openAndroidBrowserFromWineStr = openAndroidBrowserFromWine ? "t" : "f";
        if (!openAndroidBrowserFromWineStr.equals(container.getExtra("openAndroidBrowserFromWine")) || wineprefixWasUpdated) {
            WineUtils.changeBrowsersRegistryKey(container, openAndroidBrowserFromWine);
            container.putExtra("openAndroidBrowserFromWine", openAndroidBrowserFromWineStr);
            containerDataChanged = true;
        }

        if (containerDataChanged) container.saveData();
    }

    private void setupXEnvironment() {
        String rootPath = rootFS.getRootDir().getPath();
        envVars.put("MESA_DEBUG", "silent");
        envVars.put("MESA_NO_ERROR", "1");
        envVars.put("WINEPREFIX", rootPath+RootFS.WINEPREFIX);
        envVars.put("WINE_DO_NOT_CREATE_DXGI_DEVICE_MANAGER", "1");

        boolean enableWineDebug = preferences.getBoolean("enable_wine_debug", false);
        String wineDebugChannels = preferences.getString("wine_debug_channels", SettingsFragment.DEFAULT_WINE_DEBUG_CHANNELS);
        envVars.put("WINEDEBUG", enableWineDebug && !wineDebugChannels.isEmpty() ? "+"+wineDebugChannels.replace(",", ",+") : "-all");

        FileUtils.clear(rootFS.getTmpDir());

        GuestProgramLauncherComponent guestProgramLauncherComponent = new GuestProgramLauncherComponent();

        if (container != null) {
            if (preferences.getBoolean("fps_monitor_enabled", false)) envVars.put("X11_WND_GPU_INFO", "1");

            String desktopName = shortcut != null || getIntent().hasExtra("exec_path") || isDependencyInstall ? "nogui" : "shell";
            String wineStartCmd = getWineStartCommand();
            String guestExecutable = isDependencyInstall
                    ? wineInfo.loaderName()+" "+wineStartCmd
                    : wineInfo.loaderName()+" explorer /desktop="+desktopName+","+xServer.screenInfo+" "+wineStartCmd;
            guestProgramLauncherComponent.setGuestExecutable(guestExecutable);

            envVars.putAll(container.getEnvVars());
            if (shortcut != null) envVars.putAll(shortcut.getExtra("envVars"));
            if (!envVars.has("WINEESYNC")) envVars.put("WINEESYNC", "1");

            guestProgramLauncherComponent.setBox64Preset(shortcut != null ? shortcut.getExtra("box64Preset", container.getBox64Preset()) : container.getBox64Preset());
        }

        environment = new XEnvironment(this, rootFS);
        environment.addComponent(new SysVSharedMemoryComponent(xServer, UnixSocketConfig.create(rootPath, UnixSocketConfig.SYSVSHM_SERVER_PATH)));
        environment.addComponent(new XServerComponent(xServer, UnixSocketConfig.create(rootPath, UnixSocketConfig.XSERVER_PATH)));
        environment.addComponent(new NetworkInfoUpdateComponent());

        if (audioDriver.equals(AudioDrivers.ALSA)) {
            envVars.put("ANDROID_ALSA_SERVER", rootPath+UnixSocketConfig.ALSA_SERVER_PATH);
            envVars.put("ANDROID_ASERVER_USE_SHM", ALSAClient.USE_SHARED_MEMORY ? "true" : "false");

            ALSAClient.Options options = ALSAClient.Options.fromKeyValueSet(audioDriverConfig);
            environment.addComponent(new ALSAServerComponent(UnixSocketConfig.create(rootPath, UnixSocketConfig.ALSA_SERVER_PATH), options));
        }
        else if (audioDriver.equals(AudioDrivers.PULSEAUDIO)) {
            PulseAudioComponent pulseAudioComponent = new PulseAudioComponent(UnixSocketConfig.create(rootPath, UnixSocketConfig.PULSE_SERVER_PATH));
            envVars.put("PULSE_SERVER", rootPath+UnixSocketConfig.PULSE_SERVER_PATH);

            if (!audioDriverConfig.isEmpty()) {
                envVars.put("PULSE_LATENCY_MSEC", audioDriverConfig.getInt("latencyMillis", AudioDriverConfigDialog.DEFAULT_LATENCY_MILLIS));
                pulseAudioComponent.setVolume(audioDriverConfig.getFloat("volume", AudioDriverConfigDialog.DEFAULT_VOLUME));
                pulseAudioComponent.setPerformanceMode(audioDriverConfig.getInt("performanceMode", AudioDriverConfigDialog.DEFAULT_PERFORMANCE_MODE));
            }
            else envVars.put("PULSE_LATENCY_MSEC", AudioDriverConfigDialog.DEFAULT_LATENCY_MILLIS);
            environment.addComponent(pulseAudioComponent);
        }

        if (graphicsDriver[0].equals(GraphicsDrivers.VORTEK)) {
            VortekRendererComponent.Options options = VortekRendererComponent.Options.fromKeyValueSet(this, graphicsDriverConfig[0]);
            options.maxFramerate = (short)fpsLimit;
            VortekRendererComponent vortekRendererComponent = new VortekRendererComponent(xServer, UnixSocketConfig.create(rootPath, UnixSocketConfig.VORTEK_SERVER_PATH), options);
            environment.addComponent(vortekRendererComponent);
        }
        if (graphicsDriver[1].equals(GraphicsDrivers.VIRGL)) {
            environment.addComponent(new VirGLRendererComponent(xServer, UnixSocketConfig.create(rootPath, UnixSocketConfig.VIRGL_SERVER_PATH)));
        }

        guestProgramLauncherComponent.setEnvVars(envVars);
        guestProgramLauncherComponent.setTerminationCallback((status) -> {
            if (isDependencyInstall) {
                dependencyExitStatus = status;
            }
            exit();
        });
        environment.addComponent(guestProgramLauncherComponent);

        if (isGenerateWineprefix()) {
            wineInfo = getIntent().getParcelableExtra("wine_info");
            if (wineInfo != null) WineInstaller.generateWineprefix(wineInfo, environment);
        }
        if (overrideEnvVars != null) {
            envVars.putAll(overrideEnvVars);
            overrideEnvVars = null;
        }
        environment.startEnvironmentComponents();

        if (isDependencyInstall) {
            runOnUiThread(this::startInstallStatusTimer);
        }

        winHandler.start();
        envVars.clear();
        graphicsDriver = null;
        dxwrapperConfig = null;
        graphicsDriverConfig = null;
        audioDriver = null;
        audioDriverConfig = null;
        wincomponents = null;
    }

    private void setupUI() {
        FrameLayout rootView = findViewById(R.id.FLXServerDisplay);
        xServerView = new XServerSurfaceView(this, xServer);
        final VulkanRenderer renderer = xServerView.getRenderer();
        renderer.setGraphicsDriver(graphicsDriver[0]);
        renderer.setCursorVisible(false);
        renderer.setCursorColor(preferences.getInt("cursor_color", 0xffffff));
        renderer.setCursorScale(preferences.getFloat("cursor_scale", 1.0f));
        renderer.setForceWindowsFullscreen(shortcut != null && shortcut.getExtra("forceFullscreen", "0").equals("1"));
        renderer.setFpsLimit(fpsLimit);

        xServer.setRenderer(renderer);
        rootView.addView(xServerView);

        globalCursorSpeed = preferences.getFloat("cursor_speed", 1.0f);
        capturePointerOnExternalMouse = preferences.getBoolean("capture_pointer_on_external_mouse", true);
        touchpadView = new TouchpadView(this, xServer, capturePointerOnExternalMouse);
        touchpadView.setSensitivity(globalCursorSpeed);
        touchpadView.setMouseAcceleration(preferences.getBoolean("mouse_acceleration", false));
        touchpadView.setMouseAccelerationAmount(preferences.getFloat("mouse_acceleration_amount", 1.5f));
        touchpadView.setMoveCursorToTouchpoint(isMoveCursorToTouchpoint(null));
        touchpadView.setSimTouchScreen(isSimTouchScreen(null));
        touchpadView.setEnabled(!isDisableMouseInput(null));
        touchpadView.setFourFingersTapCallback(() -> {
            if (!drawerLayout.isDrawerOpen(GravityCompat.START)) drawerLayout.openDrawer(GravityCompat.START);
        });
        rootView.addView(touchpadView);

        inputControlsView = new InputControlsView(this);
        inputControlsView.setOverlayOpacity(preferences.getFloat("overlay_opacity", InputControlsView.DEFAULT_OVERLAY_OPACITY));
        inputControlsView.setTouchpadView(touchpadView);
        if (capturePointerOnExternalMouse) {
            inputControlsView.setOnCapturedPointerListener((view, event) ->
                touchpadView.isEnabled() && touchpadView.onCapturedPointer(view, event));
        }
        inputControlsView.setXServer(xServer);
        inputControlsView.setVisibility(View.GONE);
        rootView.addView(inputControlsView);

        effectiveShowFPS = preferences.getBoolean("fps_monitor_enabled", false);
        frameRating = new FrameRating(this);
        frameRating.loadPersistedElements();
        frameRating.setRenderer(lastRendererName);
        frameRating.setGpuName(lastGpuName);
        frameRating.setVisibility(effectiveShowFPS ? View.VISIBLE : View.GONE);
        rootView.addView(frameRating);

        deckControls = new DeckControlsHost(this, xServer, new File(rootFS.getRootDir(), "dev/input"));
        deckControls.setTouchMissTarget(touchpadView);
        deckControls.getView().setVisibility(View.GONE);
        rootView.addView(deckControls.getView(), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (shortcut != null) {
            String controlsProfile = shortcut.getExtra("controlsProfile");
            if (!controlsProfile.isEmpty()) {
                ControlsProfile profile = inputControlsManager.getProfile(Integer.parseInt(controlsProfile));
                if (profile != null) showInputControls(profile);
            }
        }

        if (MainActivity.DEBUG_MODE) rootView.addView(AppUtils.createDebugMsgTextView(this));
        AppUtils.observeSoftKeyboardVisibility(drawerLayout, renderer::setScreenOffsetYRelativeToCursor);

        syncFrameGenConfigFromShortcut();
        initFrameGeneration();
    }

    private void syncFrameGenConfigFromShortcut() {
        String enabled = Container.DEFAULT_FRAME_GENERATION;
        String multiplier = Container.DEFAULT_FRAME_GENERATION_MULTIPLIER;
        String flowScale = Container.DEFAULT_FRAME_GENERATION_FLOW_SCALE;

        if (container != null) {
            enabled = container.getExtra("frameGeneration", enabled);
            multiplier = container.getExtra("frameGenerationMultiplier", multiplier);
            flowScale = container.getExtra("frameGenerationFlowScale", flowScale);
        }

        if (shortcut != null) {
            enabled = shortcut.getExtra("frameGeneration", enabled);
            multiplier = shortcut.getExtra("frameGenerationMultiplier", multiplier);
            flowScale = shortcut.getExtra("frameGenerationFlowScale", flowScale);
        }

        preferences.edit()
            .putBoolean("frame_generation_enabled", "1".equals(enabled))
            .putInt("frame_generation_multiplier", parseIntOrDefault(multiplier, FRAME_GEN_DEFAULT_MULTIPLIER))
            .putInt("frame_generation_flow_scale", parseIntOrDefault(flowScale, FRAME_GEN_DEFAULT_FLOW_SCALE))
            .apply();
    }

    private int parseIntOrDefault(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        }
        catch (NumberFormatException e) {
            return fallback;
        }
    }

    private final FrameRating.OutputFrameSource frameGenOutputSource =
        new FrameRating.OutputFrameSource() {
            @Override
            public long getPresentedFrameCount() {
                return xServerView.getRenderer().getPresentedFrameCount();
            }

            @Override
            public long getGeneratedFrameCount() {
                return xServerView.getRenderer().getGeneratedFrameCount();
            }
        };

    private void syncFrameGenHud() {
        boolean enabled = preferences.getBoolean("frame_generation_enabled", false);
        if (frameRating != null) {
            frameRating.setOutputFrameSource(enabled ? frameGenOutputSource : null);
            frameRating.setFrameGenerationActive(enabled);
        }
    }

    private void initFrameGeneration() {
        if (!preferences.getBoolean("frame_generation_enabled", false)) return;

        File cache = ensureLosslessCache();
        if (cache == null) {
            AppUtils.showToast(this, R.string.frame_generation_unavailable);
            return;
        }

        VulkanRenderer renderer = xServerView.getRenderer();
        renderer.setFrameGenerationShaders(cache.getAbsolutePath());
        applyFrameGenMode();
        renderer.setFrameGenerationEnabled(true);
        syncFrameGenHud();
    }

    private File ensureLosslessCache() {
        File cache = LosslessScaling.resolveCacheFile(this, true);
        if (cache != null) return cache;

        int status = LosslessScaling.installBundled(this);
        if (status != LosslessScaling.STATUS_OK) {
            AppUtils.showToast(this, R.string.frame_generation_unavailable);
            return null;
        }
        return LosslessScaling.resolveCacheFile(this, true);
    }

    private void applyFrameGenMode() {
        VulkanRenderer renderer = xServerView.getRenderer();
        renderer.setFrameGenerationMode(
            preferences.getInt("frame_generation_multiplier", FRAME_GEN_DEFAULT_MULTIPLIER),
            preferences.getInt("frame_generation_target_rate", 0),
            preferences.getInt("frame_generation_flow_scale", FRAME_GEN_DEFAULT_FLOW_SCALE));
    }

    private void applyFrameGeneration() {
        boolean enabled = preferences.getBoolean("frame_generation_enabled", false);
        VulkanRenderer renderer = xServerView.getRenderer();

        if (enabled) {
            File cache = ensureLosslessCache();
            if (cache == null) {
                syncFrameGenHud();
                return;
            }
            renderer.setFrameGenerationShaders(cache.getAbsolutePath());
            applyFrameGenMode();
            renderer.setFrameGenerationEnabled(true);
        }
        else {
            renderer.setFrameGenerationEnabled(false);
        }
        applyFrameGenDisplayMode();
        syncFrameGenHud();
    }

    private void applyFrameGenDisplayMode() {
        VulkanRenderer renderer = xServerView.getRenderer();
        boolean requested = preferences.getBoolean("frame_generation_enabled", false);

        android.view.WindowManager.LayoutParams params = getWindow().getAttributes();
        if (!requested) {
            if (params.preferredDisplayModeId != 0) {
                params.preferredDisplayModeId = 0;
                getWindow().setAttributes(params);
            }
            renderer.setFrameGenerationRefreshRate(0f);
            return;
        }

        Display display = getDisplay();
        if (display == null) return;
        Display.Mode active = display.getMode();
        int source = fpsLimit > 0 ? fpsLimit : 60;
        int multiplier = preferences.getInt("frame_generation_multiplier", FRAME_GEN_DEFAULT_MULTIPLIER);
        int targetRate = preferences.getInt("frame_generation_target_rate", 0);
        int wanted = targetRate > 0 ? targetRate : multiplier * source;

        Display.Mode best = null;
        for (Display.Mode mode : display.getSupportedModes()) {
            if (!sameModeSize(mode, active)) continue;
            if (best == null || betterMode(mode, best, wanted, source)) best = mode;
        }
        Display.Mode selected = best != null ? best : active;
        if (selected.getModeId() != params.preferredDisplayModeId || params.preferredRefreshRate != 0f) {
            params.preferredDisplayModeId = selected.getModeId();
            params.preferredRefreshRate = 0f;
            getWindow().setAttributes(params);
        }
        renderer.setFrameGenerationRefreshRate(selected.getRefreshRate());
    }

    private boolean sameModeSize(Display.Mode mode, Display.Mode active) {
        return (mode.getPhysicalWidth() == active.getPhysicalWidth() && mode.getPhysicalHeight() == active.getPhysicalHeight())
            || (mode.getPhysicalWidth() == active.getPhysicalHeight() && mode.getPhysicalHeight() == active.getPhysicalWidth());
    }

    private boolean betterMode(Display.Mode candidate, Display.Mode current, int wanted, int sourceRate) {
        float a = candidate.getRefreshRate();
        float b = current.getRefreshRate();
        boolean aMeets = a + 0.5f >= wanted;
        boolean bMeets = b + 0.5f >= wanted;
        if (aMeets != bMeets) return aMeets;
        if (!aMeets) return a > b;
        boolean aCadence = cadenceFits(a, sourceRate);
        boolean bCadence = cadenceFits(b, sourceRate);
        if (aCadence != bCadence) return aCadence;
        return a < b;
    }

    private boolean cadenceFits(float refreshRate, int sourceRate) {
        if (refreshRate <= 0f || sourceRate <= 0 || refreshRate < sourceRate) return false;
        float ratio = refreshRate / sourceRate;
        int nearest = Math.round(ratio);
        return nearest >= 1 && Math.abs(ratio - nearest) <= 0.01f;
    }

    private void openInputControlsSettings() {
        ArrayList<ControlsProfile> profiles = inputControlsManager.getProfiles(true);
        ControlsProfile currentProfile = inputControlsView.getProfile();
        int selectedProfileId = 0;
        for (int i = 0; i < profiles.size(); i++) {
            if (profiles.get(i) == currentProfile) {
                selectedProfileId = profiles.get(i).id;
                break;
            }
        }
        Intent intent = new Intent(this, SettingsActivity.class);
        intent.putExtra("edit_input_controls", true);
        intent.putExtra("selected_profile_id", selectedProfileId);
        editInputControlsCallback = () -> {
            hideInputControls();
            inputControlsManager.loadProfiles();
            if (drawerRevealController != null) drawerRevealController.notifyInputControlsChanged();
        };
        startActivityForResult(intent, MainActivity.EDIT_INPUT_CONTROLS_REQUEST_CODE);
    }

    private void showInputControls(ControlsProfile profile) {
        inputControlsView.setProfile(profile);
        deckControls.showProfile(profile);

        touchpadView.setSensitivity(profile.getCursorSpeed() * globalCursorSpeed);
        touchpadView.setPointerButtonRightEnabled(false);
        touchpadView.setMoveCursorToTouchpoint(isMoveCursorToTouchpoint(profile));
        touchpadView.setSimTouchScreen(isSimTouchScreen(profile));
        touchpadView.setMouseAcceleration(profile.isMouseAcceleration());
        touchpadView.setMouseAccelerationAmount(profile.getMouseAccelerationAmount());
        capturePointerOnExternalMouse = profile.isCapturePointerOnExternalMouse();

        VulkanRenderer renderer = xServerView.getRenderer();
        renderer.setCursorColor(profile.getCursorColor());
        renderer.setCursorScale(profile.getCursorScale());

        touchpadView.setEnabled(!isDisableMouseInput(profile));
        updateCursorVisibility();

        winHandler.handleGamepadHotplug();
    }

    private void hideInputControls() {
        inputControlsView.setShowTouchscreenControls(true);
        inputControlsView.setProfile(null);
        deckControls.hide();

        touchpadView.setSensitivity(globalCursorSpeed);
        touchpadView.setPointerButtonLeftEnabled(true);
        touchpadView.setPointerButtonRightEnabled(true);
        touchpadView.setMoveCursorToTouchpoint(isMoveCursorToTouchpoint(null));
        touchpadView.setSimTouchScreen(isSimTouchScreen(null));
        touchpadView.setMouseAcceleration(preferences.getBoolean("mouse_acceleration", false));
        touchpadView.setMouseAccelerationAmount(preferences.getFloat("mouse_acceleration_amount", 1.5f));
        capturePointerOnExternalMouse = preferences.getBoolean("capture_pointer_on_external_mouse", true);

        VulkanRenderer renderer = xServerView.getRenderer();
        renderer.setCursorColor(preferences.getInt("cursor_color", 0xffffff));
        renderer.setCursorScale(preferences.getFloat("cursor_scale", 1.0f));

        touchpadView.setEnabled(!isDisableMouseInput(null));
        updateCursorVisibility();

        winHandler.handleGamepadHotplug();
    }

    private boolean isMoveCursorToTouchpoint(ControlsProfile profile) {
        String value = shortcut != null ? shortcut.getExtra("moveCursorToTouchpoint") : "";
        if (!value.isEmpty()) return value.equals("1");
        return profile != null ? profile.isMoveCursorToTouchpoint() : preferences.getBoolean("move_cursor_to_touchpoint", false);
    }

    private boolean isSimTouchScreen(ControlsProfile profile) {
        String value = shortcut != null ? shortcut.getExtra("simTouchScreen") : "";
        if (!value.isEmpty()) return value.equals("1");
        return profile != null && profile.isSimTouchScreen();
    }

    private boolean isDisableMouseInput(ControlsProfile profile) {
        String value = shortcut != null ? shortcut.getExtra("disableMouseInput") : "";
        if (!value.isEmpty()) return value.equals("1");
        return profile != null && profile.isDisableMouseInput();
    }

    private boolean isHideMouseCursor(ControlsProfile profile) {
        String value = shortcut != null ? shortcut.getExtra("hideMouseCursor") : "";
        if (!value.isEmpty()) return value.equals("1");
        return profile != null && profile.isHideMouseCursor();
    }

    private void updateCursorVisibility() {
        ControlsProfile profile = inputControlsView.getProfile();
        xServerView.getRenderer().setCursorVisible(!isDisableMouseInput(profile) && !isHideMouseCursor(profile));
    }

    private void extractGraphicsDriverFiles() {
        envVars.put("vblank_mode", "0");

        String cacheId = "";
        if (graphicsDriver[0].equals(GraphicsDrivers.TURNIP)) {
            cacheId += graphicsDriver[0]+"-"+graphicsDriverConfig[0].get("version", DefaultVersion.TURNIP);
        }
        else cacheId += graphicsDriver[0]+"-"+DefaultVersion.valueOf(graphicsDriver[0]);
        cacheId += "-"+graphicsDriver[1]+"-"+DefaultVersion.valueOf(graphicsDriver[1]);

        String currentGraphicsDriver = preferences.getString("current_graphics_driver", "");
        boolean changed = !cacheId.equals(currentGraphicsDriver);
        File rootDir = rootFS.getRootDir();
        File libDir = rootFS.getLibDir();

        if (changed) {
            FileUtils.delete(new File(libDir, "libvulkan_freedreno.so"));
            FileUtils.delete(new File(libDir, "libvulkan_vortek.so"));
            FileUtils.delete(new File(libDir, "libGL.so.1.7.0"));

            File vulkanICDDir = new File(rootDir, "/usr/share/vulkan/icd.d");
            FileUtils.delete(vulkanICDDir);
            vulkanICDDir.mkdirs();

            preferences.edit().putString("current_graphics_driver", cacheId).apply();
        }

        if (graphicsDriver[0].equals(GraphicsDrivers.TURNIP)) {
            TurnipConfigDialog.setEnvVars(this, graphicsDriverConfig[0], envVars);

            if (changed) {
                String version = graphicsDriverConfig[0].get("version", DefaultVersion.TURNIP);
                GeneralComponents.extractFile(GeneralComponents.Type.TURNIP, this, version, DefaultVersion.TURNIP);
            }
        }
        else if (graphicsDriver[0].equals(GraphicsDrivers.VORTEK) && (changed || MainActivity.DEBUG_MODE)) {
            TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, this, "graphics_driver/vortek-" + DefaultVersion.VORTEK + ".tzst", rootDir);
        }

        switch (graphicsDriver[1]) {
            case GraphicsDrivers.ZINK:
                envVars.put("GALLIUM_DRIVER", "zink");
                envVars.put("ZINK_CONTEXT_THREADED", "1");
                if (graphicsDriver[0].equals(GraphicsDrivers.VORTEK)) envVars.put("MESA_GL_VERSION_OVERRIDE", "3.3");

                if (changed) TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, this, "graphics_driver/zink-"+DefaultVersion.ZINK+".tzst", rootDir);
                break;
            case GraphicsDrivers.VIRGL:
                envVars.put("GALLIUM_DRIVER", "virpipe");
                envVars.put("VIRGL_NO_READBACK", "true");
                envVars.put("VIRGL_SERVER_PATH", rootDir+UnixSocketConfig.VIRGL_SERVER_PATH);
                VirGLConfigDialog.setEnvVars(graphicsDriverConfig[1], envVars);

                if (changed) TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, this, "graphics_driver/virgl-"+DefaultVersion.VIRGL+".tzst", rootDir);
                break;
            case GraphicsDrivers.GLADIO:
                envVars.put("GLADIO_NO_ERROR", "1");

                if (changed || MainActivity.DEBUG_MODE) TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, this, "graphics_driver/gladio-"+DefaultVersion.GLADIO+".tzst", rootDir);
                break;
        }
    }

    private void showTouchpadHelpDialog() {
        ContentDialog dialog = new ContentDialog(this, R.layout.touchpad_help_dialog);
        dialog.setTitle(R.string.touchpad_help);
        dialog.setIcon(R.drawable.icon_help);
        dialog.findViewById(R.id.BTCancel).setVisibility(View.GONE);
        dialog.show();
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        return !inputControlsView.onGenericMotionEvent(event) && !winHandler.onGenericMotionEvent(event) && !touchpadView.onExternalMouseEvent(event) && super.dispatchGenericMotionEvent(event);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        return (!inputControlsView.onKeyEvent(event) && !winHandler.onKeyEvent(event) && xServer.keyboard.onKeyEvent(event)) ||
               (!ExternalController.isGameController(event.getDevice()) && super.dispatchKeyEvent(event));
    }

    public InputControlsView getInputControlsView() {
        return inputControlsView;
    }

    private boolean extractDXWrapperFiles() {
        String cacheId = "";
        if (dxwrapper.equals(DXWrappers.DXVK)) {
            DXVKConfigDialog.setEnvVars(this, dxwrapperConfig[0], envVars, fpsLimit);
            WineD3DConfigDialog.setEnvVars(new KeyValueSet(), envVars);
            cacheId += dxwrapper+"-"+dxwrapperConfig[0].get("version", DefaultVersion.DXVK(graphicsDriver[0]));
        }
        else if (dxwrapper.equals(DXWrappers.WINED3D)) {
            WineD3DConfigDialog.setEnvVars(dxwrapperConfig[0], envVars);
            cacheId += dxwrapper+"-"+dxwrapperConfig[0].get("version", DefaultVersion.WINED3D);
        }

        String ddrawWrapper = dxwrapperConfig[0].get("ddrawWrapper", DXWrappers.WINED3D);
        cacheId += "-"+DXWrappers.VKD3D+"-"+dxwrapperConfig[1].get("version", DefaultVersion.VKD3D)+"-"+ddrawWrapper;
        boolean changed = !cacheId.equals(container.getExtra("dxwrapper"));
        VKD3DConfigDialog.setEnvVars(dxwrapperConfig[1], envVars);

        if (ddrawWrapper.equals(DXWrappers.CNC_DDRAW)) envVars.put("CNC_DDRAW_CONFIG_FILE", "C:\\ProgramData\\cnc-ddraw\\ddraw.ini");

        if (!changed) return false;
        container.putExtra("dxwrapper", cacheId);

        File rootDir = rootFS.getRootDir();
        File windowsDir = new File(rootDir, RootFS.WINEPREFIX+"/drive_c/windows");

        if (dxwrapper.equals(DXWrappers.WINED3D)) {
            String version = dxwrapperConfig[0].get("version", DefaultVersion.WINED3D);
            if (version.equals(WineInfo.MAIN_WINE_VERSION)) {
                final String[] dlls = {"d3d8.dll", "d3d9.dll", "d3d10.dll", "d3d10_1.dll", "d3d10core.dll", "d3d11.dll", "d3d12.dll", "d3d12core.dll", "dxgi.dll", "ddraw.dll", "wined3d.dll"};
                restoreBuiltinDllFiles(dlls);
            }
            else GeneralComponents.extractFile(GeneralComponents.Type.WINED3D, this, version, DefaultVersion.WINED3D);
        }
        else if (dxwrapper.equals(DXWrappers.DXVK)) {
            final boolean[] hasD3D8DllFile = {false};
            final boolean[] hasD3D10DllFile = {false};

            GeneralComponents.extractFile(GeneralComponents.Type.DXVK, this, dxwrapperConfig[0].get("version"), DefaultVersion.DXVK(graphicsDriver[0]), (destination, size) -> {
                String name = destination.getName();
                if (name.equals("d3d10.dll")) {
                    hasD3D10DllFile[0] = true;
                }
                else if (name.equals("d3d8.dll")) {
                    hasD3D8DllFile[0] = true;
                }
                return destination;
            });

            if (!hasD3D8DllFile[0]) {
                TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, this, "dxwrapper/d8vk-"+DefaultVersion.D8VK+".tzst", windowsDir);
            }
            if (!hasD3D10DllFile[0]) restoreBuiltinDllFiles("d3d10.dll", "d3d10_1.dll");
        }

        GeneralComponents.extractFile(GeneralComponents.Type.VKD3D, this, dxwrapperConfig[1].get("version"), DefaultVersion.VKD3D);

        File containerSysWoW64Dir = new File(rootDir, RootFS.WINEPREFIX+"/drive_c/windows/syswow64");
        FileUtils.delete(new File(containerSysWoW64Dir, "ddraw_.dll"));

        switch (ddrawWrapper) {
            case DXWrappers.CNC_DDRAW:
                final String assetDir = "dxwrapper/cnc-ddraw-"+DefaultVersion.CNC_DDRAW;
                File configFile = new File(rootDir, RootFS.WINEPREFIX+"/drive_c/ProgramData/cnc-ddraw/ddraw.ini");
                if (!configFile.isFile()) FileUtils.copy(this, assetDir+"/ddraw.ini", configFile);
                File shadersDir = new File(rootDir, RootFS.WINEPREFIX+"/drive_c/ProgramData/cnc-ddraw/Shaders");
                FileUtils.delete(shadersDir);
                FileUtils.copy(this, assetDir+"/Shaders", shadersDir);
                TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, this, assetDir+"/ddraw.tzst", windowsDir);
                break;
            case DXWrappers.D7VK:
                restoreBuiltinDllFiles("ddraw.dll");
                (new File(containerSysWoW64Dir, "ddraw.dll")).renameTo(new File(containerSysWoW64Dir, "ddraw_.dll"));
                TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, this, "dxwrapper/d7vk-"+DefaultVersion.D7VK+".tzst", windowsDir);
                break;
            default:
                restoreBuiltinDllFiles("ddraw.dll");
                break;
        }
        return true;
    }

    private void extractWinComponentFiles() {
        File rootDir = rootFS.getRootDir();
        File windowsDir = new File(rootDir, RootFS.WINEPREFIX+"/drive_c/windows");
        File systemRegFile = new File(rootDir, RootFS.WINEPREFIX+"/system.reg");

        try {
            JSONObject wincomponentsJSONObject = new JSONObject(FileUtils.readString(this, "wincomponents/wincomponents.json"));
            Iterator<String[]> oldWinComponentsIter = new KeyValueSet(container.getExtra("wincomponents", Container.FALLBACK_WINCOMPONENTS)).iterator();
            ArrayList<String> builtinDlls = new ArrayList<>();

            for (String[] wincomponent : new KeyValueSet(wincomponents)) {
                if (wincomponent[1].equals(oldWinComponentsIter.next()[1])) continue;
                String identifier = wincomponent[0];
                boolean useNative = wincomponent[1].equals("1");

                if (useNative) {
                    TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, this, "wincomponents/"+identifier+".tzst", windowsDir);
                }
                else {
                    JSONObject wincomponentJSONObject = wincomponentsJSONObject.getJSONObject(identifier);
                    if (wincomponentJSONObject.getBoolean("restoreBuiltinDlls")) {
                        JSONArray dlnames = wincomponentJSONObject.getJSONArray("dlnames");
                        for (int i = 0; i < dlnames.length(); i++) {
                            String dlname = dlnames.getString(i);
                            builtinDlls.add(!dlname.endsWith(".exe") ? dlname+".dll" : dlname);
                        }
                    }
                    else {
                        TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, this, "wincomponents/"+identifier+".tzst", windowsDir, (destination, size) -> {
                            String name = destination.getName();
                            if (name.endsWith(".dll") || name.endsWith(".manifest") || name.endsWith("_deadbeef")) FileUtils.delete(destination);
                            return null;
                        });
                    }
                }

                WineUtils.setWinComponentRegistryKeys(systemRegFile, identifier, useNative);
            }

            if (!builtinDlls.isEmpty()) restoreBuiltinDllFiles(builtinDlls.toArray(new String[0]));
            WineUtils.overrideWinComponentDlls(this, container, wincomponents);
        }
        catch (JSONException e) {}
    }

    private void restoreBuiltinDllFiles(final String... dlls) {
        File rootDir = rootFS.getRootDir();
        File wineDir = new File(rootDir, rootFS.getWinePath());
        File wineSystem32Dir = new File(wineDir, "/lib/wine/x86_64-windows");
        File wineSysWoW64Dir = new File(wineDir, "/lib/wine/i386-windows");
        File containerSystem32Dir = new File(rootDir, RootFS.WINEPREFIX+"/drive_c/windows/system32");
        File containerSysWoW64Dir = new File(rootDir, RootFS.WINEPREFIX+"/drive_c/windows/syswow64");;

        for (String dll : dlls) {
            FileUtils.copy(new File(wineSysWoW64Dir, dll), new File(containerSysWoW64Dir, dll));
            FileUtils.copy(new File(wineSystem32Dir, dll), new File(containerSystem32Dir, dll));
        }
    }

    private boolean isGenerateWineprefix() {
        return getIntent().getBooleanExtra("generate_wineprefix", false);
    }

    private String getWineStartCommand() {
        if (bootExePath != null && !bootExePath.isEmpty()) {
            String cmd = bootExePath;
            if (bootExeArgs != null && !bootExeArgs.isEmpty()) cmd += " "+bootExeArgs;
            return cmd;
        }

        String cmdArgs = "";
        String execPath = null;
        String execArgs = "";

        if (shortcut != null) {
            execArgs = shortcut.getExtra("execArgs");
            execArgs = !execArgs.isEmpty() ? " "+execArgs : "";

            if (shortcut.isLinkPath()) {
                cmdArgs = "\""+shortcut.path+"\""+execArgs;
            }
            else execPath = shortcut.path;
        }
        else {
            Intent intent = getIntent();
            if (intent.hasExtra("exec_path")) {
                execPath = WineUtils.unixToDOSPath(intent.getStringExtra("exec_path"), container);

                if (execPath.endsWith(".lnk")) {
                    cmdArgs = "\""+execPath+"\"";
                    execPath = null;
                }
            }
        }

        if (execPath != null) {
            String execDir = FileUtils.getDirname(execPath);
            String filename = FileUtils.getName(execPath);
            int dotIndex, spaceIndex;
            if ((dotIndex = filename.lastIndexOf(".")) != -1 && (spaceIndex = filename.indexOf(" ", dotIndex)) != -1) {
                execArgs = filename.substring(spaceIndex+1)+execArgs;
                filename = filename.substring(0, spaceIndex);
            }
            cmdArgs = "/dir "+StringUtils.escapeDOSPath(execDir)+" \""+filename+"\""+execArgs;
        }

        if (cmdArgs.isEmpty()) cmdArgs = "/dir C:\\windows \"wfm.exe\"";

        if (overrideEnvVars != null && overrideEnvVars.has("EXTRA_EXEC_ARGS")) {
            cmdArgs += " "+overrideEnvVars.get("EXTRA_EXEC_ARGS");
            overrideEnvVars.remove("EXTRA_EXEC_ARGS");
        }
        return "C:\\windows\\winhandler.exe "+cmdArgs;
    }

    public XServer getXServer() {
        return xServer;
    }

    public WinHandler getWinHandler() {
        return winHandler;
    }

    public XServerSurfaceView getXServerView() {
        return xServerView;
    }

    public Container getContainer() {
        return container;
    }

    public RootFS getRootFs() {
        return rootFS;
    }

    public EnvVars getOverrideEnvVars() {
        if (overrideEnvVars == null) overrideEnvVars = new EnvVars();
        return overrideEnvVars;
    }

    public String getDXWrapper() {
        return dxwrapper;
    }

    public void setDXWrapper(String dxwrapper) {
        this.dxwrapper = dxwrapper;
    }

    public ScreenInfo getScreenInfo() {
        return screenInfo;
    }

    public void setScreenInfo(ScreenInfo screenInfo) {
        this.screenInfo = screenInfo;
    }

    private ScreenInfo resolveScreenInfo(String value) {
        if (!value.equals("native")) return new ScreenInfo(value);

        int width = AppUtils.getScreenWidth();
        int height = AppUtils.getScreenHeight();
        return new ScreenInfo(width - (width % 2), height - (height % 2));
    }

    private int parseFpsLimit(String value) {
        try {
            return Math.max(0, Integer.parseInt(value));
        }
        catch (NumberFormatException e) {
            return 0;
        }
    }

    public String getWinComponents() {
        return wincomponents;
    }

    public void setWinComponents(String wincomponents) {
        this.wincomponents = wincomponents;
    }

    public DebugDialog getDebugDialog() {
        return debugDialog;
    }

    public String getScreenEffectProfile() {
        return screenEffectProfile;
    }

    public void setScreenEffectProfile(String screenEffectProfile) {
        this.screenEffectProfile = screenEffectProfile;
    }

    private List<String> getScreenEffectProfileNames() {
        LinkedHashSet<String> profiles = new LinkedHashSet<>(preferences.getStringSet("screen_effect_profiles", new LinkedHashSet<>()));
        ArrayList<String> names = new ArrayList<>();
        for (String profile : profiles) names.add(profile.split(":")[0]);
        return names;
    }

    private void loadScreenEffectProfile(String name) {
        LinkedHashSet<String> profiles = new LinkedHashSet<>(preferences.getStringSet("screen_effect_profiles", new LinkedHashSet<>()));
        for (String profile : profiles) {
            String[] parts = profile.split(":");
            if (parts[0].equals(name)) {
                if (parts.length > 1 && !parts[1].isEmpty()) {
                    KeyValueSet settings = new KeyValueSet(parts[1]);
                    setScreenEffectColor(settings.getFloat("brightness", 0.0f), settings.getFloat("contrast", 1.0f), settings.getFloat("gamma", 1.0f));
                    setScreenEffectFXAA(settings.getBoolean("fxaa", false));
                    setScreenEffectCRT(settings.getBoolean("crt_shader", false));
                }
                else resetScreenEffects();
                break;
            }
        }
    }

    private void setScreenEffectColor(Float brightness, Float contrast, Float gamma) {
        VulkanRenderer renderer = xServerView.getRenderer();
        ColorEffect colorEffect = renderer.effectComposer.getEffect(ColorEffect.class);
        if (colorEffect == null) colorEffect = new ColorEffect();

        if (brightness != null) colorEffect.setBrightness(brightness / 100.0f);
        if (contrast != null) colorEffect.setContrast(contrast / 100.0f);
        if (gamma != null) colorEffect.setGamma(gamma);

        if (colorEffect.getBrightness() != 0.0f || colorEffect.getContrast() != 0.0f || colorEffect.getGamma() != 1.0f) {
            renderer.effectComposer.addEffect(colorEffect);
        }
        else renderer.effectComposer.removeEffect(colorEffect);
    }

    private void setScreenEffectFXAA(boolean enabled) {
        VulkanRenderer renderer = xServerView.getRenderer();
        FXAAEffect fxaaEffect = renderer.effectComposer.getEffect(FXAAEffect.class);
        if (enabled) {
            if (fxaaEffect == null) renderer.effectComposer.addEffect(new FXAAEffect());
        }
        else if (fxaaEffect != null) renderer.effectComposer.removeEffect(fxaaEffect);
    }

    private void setScreenEffectCRT(boolean enabled) {
        VulkanRenderer renderer = xServerView.getRenderer();
        CRTEffect crtEffect = renderer.effectComposer.getEffect(CRTEffect.class);
        if (enabled) {
            if (crtEffect == null) renderer.effectComposer.addEffect(new CRTEffect());
        }
        else if (crtEffect != null) renderer.effectComposer.removeEffect(crtEffect);
    }

    private void resetScreenEffects() {
        VulkanRenderer renderer = xServerView.getRenderer();
        ColorEffect colorEffect = renderer.effectComposer.getEffect(ColorEffect.class);
        if (colorEffect != null) renderer.effectComposer.removeEffect(colorEffect);

        FXAAEffect fxaaEffect = renderer.effectComposer.getEffect(FXAAEffect.class);
        if (fxaaEffect != null) renderer.effectComposer.removeEffect(fxaaEffect);

        CRTEffect crtEffect = renderer.effectComposer.getEffect(CRTEffect.class);
        if (crtEffect != null) renderer.effectComposer.removeEffect(crtEffect);
    }

    private void saveScreenEffectProfile() {
        if (screenEffectProfile == null) return;

        VulkanRenderer renderer = xServerView.getRenderer();
        ColorEffect colorEffect = renderer.effectComposer.getEffect(ColorEffect.class);
        FXAAEffect fxaaEffect = renderer.effectComposer.getEffect(FXAAEffect.class);
        CRTEffect crtEffect = renderer.effectComposer.getEffect(CRTEffect.class);

        KeyValueSet settings = new KeyValueSet();
        settings.put("brightness", colorEffect != null ? colorEffect.getBrightness() * 100.0f : 0.0f);
        settings.put("contrast", colorEffect != null ? colorEffect.getContrast() * 100.0f : 0.0f);
        settings.put("gamma", colorEffect != null ? colorEffect.getGamma() : 1.0f);
        settings.put("fxaa", fxaaEffect != null);
        settings.put("crt_shader", crtEffect != null);

        LinkedHashSet<String> oldProfiles = new LinkedHashSet<>(preferences.getStringSet("screen_effect_profiles", new LinkedHashSet<>()));
        LinkedHashSet<String> newProfiles = new LinkedHashSet<>();

        for (String profile : oldProfiles) {
            String name = profile.split(":")[0];
            newProfiles.add(name.equals(screenEffectProfile) ? screenEffectProfile+":"+settings : profile);
        }

        preferences.edit().putStringSet("screen_effect_profiles", newProfiles).apply();
    }

    private void addScreenEffectProfile(String name) {
        LinkedHashSet<String> profiles = new LinkedHashSet<>(preferences.getStringSet("screen_effect_profiles", new LinkedHashSet<>()));
        String cleanName = name.replace(":", "");
        for (String profile : profiles) {
            if (profile.split(":")[0].equals(cleanName)) return;
        }
        profiles.add(cleanName+":");
        preferences.edit().putStringSet("screen_effect_profiles", profiles).apply();
        screenEffectProfile = cleanName;
        saveScreenEffectProfile();
    }

    private void removeScreenEffectProfile(String targetName) {
        LinkedHashSet<String> profiles = new LinkedHashSet<>(preferences.getStringSet("screen_effect_profiles", new LinkedHashSet<>()));
        for (String profile : profiles) {
            if (profile.split(":")[0].equals(targetName)) {
                profiles.remove(profile);
                break;
            }
        }
        preferences.edit().putStringSet("screen_effect_profiles", profiles).apply();
        screenEffectProfile = null;
        resetScreenEffects();
    }

    private void changeWineAudioDriver() {
        if (!audioDriver.equals(container.getExtra("audioDriver"))) {
            File rootDir = rootFS.getRootDir();
            File userRegFile = new File(rootDir, RootFS.WINEPREFIX+"/user.reg");
            try (WineRegistryEditor registryEditor = new WineRegistryEditor(userRegFile)) {
                if (audioDriver.equals(AudioDrivers.ALSA)) {
                    registryEditor.setStringValue("Software\\Wine\\Drivers", "Audio", "alsa");
                }
                else if (audioDriver.equals(AudioDrivers.PULSEAUDIO)) {
                    registryEditor.setStringValue("Software\\Wine\\Drivers", "Audio", "pulse");
                }
            }
            container.putExtra("audioDriver", audioDriver);
            container.saveData();
        }
    }

    private void applyGeneralPatches(Container container) {
        File rootDir = rootFS.getRootDir();
        FileUtils.delete(new File(rootDir, "/opt/apps"));
        TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, this, "rootfs_patches.tzst", rootDir);
        TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, this, "pulseaudio.tzst", new File(getFilesDir(), "pulseaudio"));
        WineUtils.applySystemTweaks(this, wineInfo);
        container.putExtra("dxwrapper", null);
        container.putExtra("desktopTheme", null);
        SettingsFragment.resetPreferenceVersions(this);
    }

    public void changeFrameRatingVisibility(Window window, boolean visible) {
        if (frameRating == null) return;
        if (visible) {
            if (window.id == frameRatingWindowId) return;
            Window frameRatingWindow = findFrameRatingWindow(window);
            if (frameRatingWindow != null) {
                frameRatingWindowId = frameRatingWindow.id;
                frameRating.reset();
                if (effectiveShowFPS) {
                    runOnUiThread(() -> frameRating.setVisibility(View.VISIBLE));
                }
            }
        }
        else if (window.id == frameRatingWindowId) {
            frameRatingWindowId = -1;
            runOnUiThread(() -> frameRating.setVisibility(View.GONE));
        }
    }

    private Window findFrameRatingWindow(Window window) {
        Window child = window.getChildAt(0);
        boolean viewable = window.attributes.isMapped() && window.getWidth() >= ScreenInfo.MIN_WIDTH && window.getHeight() >= ScreenInfo.MIN_HEIGHT;
        if (viewable && (window.isSurface() || (child != null && child.isSurface()))) {
            return window.isSurface() ? window : child;
        }
        if (window.isSurface() && !window.isApplicationWindow()) {
            Window parent = window.getParent();
            if (parent != null && parent.isApplicationWindow() && !parent.isSurface()) return window;
        }
        return null;
    }

    private boolean shouldRecordFpsFrame(Window window, WindowManager.FrameSource source) {
        if (!effectiveShowFPS || frameRating == null || window == null) return false;
        if (source == WindowManager.FrameSource.UNKNOWN) return false;
        if (frameRatingWindowId == window.id) return true;
        if (isRelatedToFrameRatingWindow(window)) return true;
        return frameRatingWindowId == -1 || isLikelyGameFrameWindow(window);
    }

    private boolean isRelatedToFrameRatingWindow(Window window) {
        if (xServer == null || frameRatingWindowId == -1 || window == null) return false;
        Window target = xServer.windowManager.getWindow(frameRatingWindowId);
        if (target == null) return false;

        Window cursor = window;
        while (cursor != null) {
            if (cursor == target) return true;
            cursor = cursor.getParent();
        }

        cursor = target;
        while (cursor != null) {
            if (cursor == window) return true;
            cursor = cursor.getParent();
        }

        return false;
    }

    private boolean isLikelyGameFrameWindow(Window window) {
        if (xServer == null || window == null || window == xServer.windowManager.rootWindow) return false;
        if (!window.isInputOutput() || !window.attributes.isMapped()) return false;
        int area = window.getWidth() * window.getHeight();
        int screenArea = xServer.screenInfo.width * xServer.screenInfo.height;
        return window.isApplicationWindow() || area >= Math.max(1, screenArea / 4);
    }

    private void syncFrameRatingWithExistingWindows() {
        if (frameRating == null || xServer == null) return;

        Window bestWindow = null;
        String bestRenderer = null;
        String bestGpu = null;
        int bestScore = -1;

        for (Window window : xServer.windowManager.getWindows()) {
            if (window.id == xServer.windowManager.rootWindow.id) continue;

            Property prop = window.getProperty(Atom.getId("_MESA_DRV_ENGINE_NAME"));
            if (prop == null) prop = window.getProperty(Atom.getId("_MESA_DRV_RENDERER"));
            if (prop == null) prop = window.getProperty(Atom.getId("_UTIL_LAYER"));

            if (prop == null) continue;

            int score = 0;
            if (window.isApplicationWindow()) score += 100000000;
            if (window.attributes.isMapped()) score += 10000000;

            String rName = prop.toString().toLowerCase(Locale.ROOT);
            if (rName.contains("vkd3d")) {
                score += 6000000;
            } else if (rName.contains("dxvk")) {
                score += 5000000;
            } else if (rName.contains("zink")) {
                score += 4500000;
            } else if (rName.contains("vulkan") || rName.contains("turnip")) {
                score += 4000000;
            }

            score += Math.min(window.getWidth() * window.getHeight(), 3000000);

            if (score > bestScore) {
                bestScore = score;
                bestWindow = window;
                bestRenderer = prop.toString();
                Property gpuProp = window.getProperty(Atom.getId("_MESA_DRV_GPU_NAME"));
                bestGpu = gpuProp != null ? gpuProp.toString() : null;
            }
        }

        if (bestWindow != null) {
            lastRendererName = bestRenderer;
            lastGpuName = bestGpu;
            if (bestWindow.id != frameRatingWindowId) {
                frameRatingWindowId = bestWindow.id;
                frameRating.reset();
            }
        } else {
            for (Window window : xServer.windowManager.getWindows()) {
                if (window.id == xServer.windowManager.rootWindow.id) continue;
                Window frameRatingWindow = findFrameRatingWindow(window);
                if (frameRatingWindow != null) {
                    if (frameRatingWindow.id != frameRatingWindowId) {
                        frameRatingWindowId = frameRatingWindow.id;
                        frameRating.reset();
                    }
                    break;
                }
            }
        }

        frameRating.setRenderer(lastRendererName);
        frameRating.setGpuName(lastGpuName);
    }

    public boolean verifyUserRegistry() {
        File userRegFile = new File(rootFS.getRootDir(), RootFS.WINEPREFIX+"/user.reg");
        String lastModified = String.valueOf(userRegFile.lastModified());

        if (!lastModified.equals(container.getExtra("userRegLastModified"))) {
            try (WineRegistryEditor registryEditor = new WineRegistryEditor(userRegFile)) {
                registryEditor.removeKey("Software\\Wow6432Node\\Wine", true);
            }

            container.putExtra("userRegLastModified", lastModified);
            return true;
        }
        else return false;
    }
}