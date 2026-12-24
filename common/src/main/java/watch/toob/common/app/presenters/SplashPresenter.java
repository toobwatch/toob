package watch.toob.common.app.presenters;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;

import watch.toob.mediaserviceinterfaces.oauth.Account;
import watch.toob.mediaserviceinterfaces.data.MediaGroup;
import watch.toob.sharedutils.helpers.Helpers;
import watch.toob.sharedutils.helpers.MessageHelpers;
import watch.toob.sharedutils.mylogger.Log;
import watch.toob.sharedutils.prefs.GlobalPreferences;
import watch.toob.sharedutils.rx.RxHelper;
import watch.toob.common.R;
import watch.toob.common.app.models.data.Playlist;
import watch.toob.common.app.models.data.Video;
import watch.toob.common.app.models.playback.service.VideoStateService;
import watch.toob.common.app.presenters.base.BasePresenter;
import watch.toob.common.app.presenters.dialogs.AccountSelectionPresenter;
import watch.toob.common.app.views.BrowseView;
import watch.toob.common.app.views.SplashView;
import watch.toob.common.app.views.ViewManager;
import watch.toob.common.misc.ChildMode;
import watch.toob.common.misc.DeviceKind;
import watch.toob.common.misc.MasterLock;
import watch.toob.common.misc.StartupTasks;
import watch.toob.common.prefs.AccountsData;
import watch.toob.common.prefs.GeneralData;
import watch.toob.common.proxy.ProxyManager;
import watch.toob.common.utils.IntentExtractor;
import watch.toob.common.utils.SimpleEditDialog;
import watch.toob.common.utils.Utils;
import watch.toob.youtubeapi.service.YouTubeServiceManager;

import java.util.ArrayList;
import java.util.List;

public class SplashPresenter extends BasePresenter<SplashView> {
    private static final String TAG = SplashPresenter.class.getSimpleName();
    @SuppressLint("StaticFieldLeak")
    private static SplashPresenter sInstance;
    private static boolean sRunOnce;
    private boolean mRunPerInstance;
    private final List<IntentProcessor> mIntentChain = new ArrayList<>();
    private String mBridgePackageName;
    private final Runnable mWarmUpCacheTask = () -> YouTubeServiceManager.instance().warmUpCacheIfNeeded();

    private interface IntentProcessor {
        boolean process(Intent intent);
    }

    private SplashPresenter(Context context) {
        super(context);
    }

    public static SplashPresenter instance(Context context) {
        if (sInstance == null) {
            sInstance = new SplashPresenter(context);
        }

        sInstance.setContext(context);

        return sInstance;
    }

    public static void unhold() {
        if (sInstance != null) {
            Utils.removeCallbacks(sInstance.mWarmUpCacheTask);
        }
        sInstance = null;
    }

    @Override
    public void onViewInitialized() {
        if (getView() == null) {
            return;
        }

        Utils.cancelFinishTheApp(getContext());

        runOnceTasks();
        runPerInstanceTasks();
        runPerViewTasks();
    }

    private void runOnceTasks() {
        if (!sRunOnce) {
            sRunOnce = true;
            RxHelper.setupGlobalErrorHandler();
            initGlobalPrefs();
            initProxy();
            initVideoStateService();
        }
    }

    private void runPerInstanceTasks() {
        if (!mRunPerInstance) {
            mRunPerInstance = true;
            initIntentChain();
            Utils.post(mWarmUpCacheTask);
        }
    }

    private void runPerViewTasks() {
        StartupTasks.run(getContext());

        checkMasterPassword(() -> applyNewIntent(getView().getNewIntent()));

        showAccountSelectionIfNeeded();
        checkAccountPassword();
    }

    private void showAccountSelectionIfNeeded() {
        AccountSelectionPresenter.instance(getContext()).show();
    }

    private void checkAccountPassword() {
        AccountsData data = AccountsData.instance(getContext());
        if (data.getAccountPassword() != null) {
            data.setPasswordAccepted(false);
            PlaybackPresenter.instance(getContext()).forceFinish();
            BrowsePresenter.instance(getContext()).updateSections();
        }
    }

    private void initVideoStateService() {
        if (getContext() != null) {
            VideoStateService.instance(getContext());
        }
    }

    private void initGlobalPrefs() {
        Log.d(TAG, "initGlobalData called...");

        if (getContext() != null) {
            GlobalPreferences.instance(getContext());
        }
    }

    private void initProxy() {
        if (getContext() != null) {
            if (GeneralData.instance(getContext()).isProxyEnabled()) {
                new ProxyManager(getContext()).configureSystemProxy();
            }
        }
    }

    public String getBridgePackageName() {
        return mBridgePackageName;
    }

    private void initIntentChain() {
        mIntentChain.add(intent -> {
            String accountName = IntentExtractor.extractAccountName(intent);

            if (accountName != null) {
                List<Account> accounts = getSignInService().getAccounts();
                for (Account account : accounts) {
                    if (Helpers.equals(account.getName(), accountName)) {
                        AccountSelectionPresenter.instance(getContext()).selectAccount(account);
                        break;
                    }
                }
            }

            return false;
        });

        mIntentChain.add(intent -> {
            boolean isBlockedKind = IntentExtractor.extractSearchText(intent) != null || IntentExtractor.isStartVoiceCommand(intent)
                    || IntentExtractor.extractChannelId(intent) != null || IntentExtractor.extractPlaylistId(intent) != null;

            if (isBlockedKind && ChildMode.denyLink(getContext())) {
                getViewManager().startDefaultView();
                return true;
            }

            return false;
        });

        mIntentChain.add(intent -> {
            String searchText = IntentExtractor.extractSearchText(intent);

            if (searchText != null || IntentExtractor.isStartVoiceCommand(intent)) {
                SearchPresenter searchPresenter = SearchPresenter.instance(getContext());
                if (searchText == null) {
                    searchPresenter.startVoice();
                } else if (IntentExtractor.isInstantPlayCommand(intent)) {
                    searchPresenter.startPlay(searchText);
                } else {
                    searchPresenter.startSearch(searchText);
                }
                return true;
            }

            return false;
        });

        mIntentChain.add(intent -> {
            String channelId = IntentExtractor.extractChannelId(intent);

            if (channelId != null) {
                ChannelPresenter channelPresenter = ChannelPresenter.instance(getContext());
                channelPresenter.openChannel(channelId);
                return true;
            }

            return false;
        });

        mIntentChain.add(intent -> {
            String playlistId = IntentExtractor.extractPlaylistId(intent);

            if (playlistId != null) {
                Video video = new Video();
                video.playlistId = playlistId;
                ChannelUploadsPresenter.instance(getContext()).openChannel(video);
                return true;
            }

            return false;
        });

        mIntentChain.add(intent -> {
            String videoId = IntentExtractor.extractVideoId(intent);

            if (videoId != null) {
                long timeMs = IntentExtractor.extractVideoTimeMs(intent);
                PlaybackPresenter playbackPresenter = PlaybackPresenter.instance(getContext());

                if (IntentExtractor.isAddToQueueIntent(intent) && playbackPresenter.getView() != null && playbackPresenter.getVideo() != null) {
                    addToPlaybackQueue(videoId, timeMs);
                    return true;
                }

                boolean finishOnEnded = IntentExtractor.hasFinishOnEndedFlag(intent);
                boolean incognito = IntentExtractor.isIncognitoIntent(intent);
                playbackPresenter.openVideo(videoId, finishOnEnded, timeMs, incognito);

                enablePlayerOnlyModeIfNeeded(intent);

                return true;
            }

            return false;
        });

        mIntentChain.add(intent -> {
            if (!GeneralData.instance(getContext()).isSelectChannelSectionEnabled()) {
                return false;
            }

            int sectionId = -1;

            if (IntentExtractor.isSubscriptionsUrl(intent)) {
                sectionId = MediaGroup.TYPE_SUBSCRIPTIONS;
            } else if (IntentExtractor.isHistoryUrl(intent)) {
                sectionId = MediaGroup.TYPE_HISTORY;
            } else if (IntentExtractor.isRecommendedUrl(intent)) {
                sectionId = MediaGroup.TYPE_HOME;
            }

            if (sectionId != -1) {
                getViewManager().startDefaultView();
                BrowsePresenter.instance(getContext()).selectSection(sectionId);

                return true;
            }

            return false;
        });

        mIntentChain.add(intent -> {
            ViewManager viewManager = getViewManager();
            viewManager.startDefaultView();

            if (IntentExtractor.hasData(intent) && !IntentExtractor.isATVChannelUrl(intent) && !IntentExtractor.isRootUrl(intent)) {
                MessageHelpers.showLongMessage(getContext(), R.string.toob_cant_open);
            }

            return true;
        });
    }

    public void applyNewIntent(Intent intent) {
        if (intent != null) {
            String oldBridgeName = mBridgePackageName;
            mBridgePackageName = intent.getStringExtra("bridge_package_name");
            if (!Helpers.equals(oldBridgeName, mBridgePackageName)) {
                updateBadgeIcon();
            }
        }

        for (IntentProcessor processor : mIntentChain) {
            if (processor.process(intent)) {
                break;
            }
        }
    }

    private void checkMasterPassword(Runnable onSuccess) {
        String password = GeneralData.instance(getContext()).getMasterPassword();

        if (password == null || DeviceKind.isTouch(getContext()) || MasterLock.isAccepted()) {
            onSuccess.run();
            getView().finishView();
        } else {
            SimpleEditDialog.showPassword(
                    getContext(),
                    getContext().getString(R.string.enter_master_password),
                    null,
                    newValue -> {
                        if (Utils.passwordMatch(password, newValue)) {
                            MasterLock.acceptVisit(getContext());
                            onSuccess.run();
                            return true;
                        }

                        return false;
                    },
                    () -> getView().finishView()
            );
        }
    }

    private void addToPlaybackQueue(String videoId, long timeMs) {
        Video video = Video.from(videoId);
        video.fromQueue = true;
        video.pendingPosMs = timeMs;
        Playlist.instance().addToQueue(video);

        Context context = getContext();
        String added = context.getString(R.string.added_to_playback_queue);

        RxHelper.execute(
                YouTubeServiceManager.instance().getMediaItemService().getMetadataObserve(videoId),
                metadata -> {
                    video.title = metadata.getTitle();
                    video.author = metadata.getAuthor();
                    MessageHelpers.showMessage(context, String.format("%s: %s", video.getTitle(), added));
                },
                error -> MessageHelpers.showMessage(context, added)
        );
    }

    private void enablePlayerOnlyModeIfNeeded(Intent intent) {
        ViewManager viewManager = getViewManager();

        boolean isRestartIntent = IntentExtractor.isRestartIntent(intent);
        boolean isATVIntent = IntentExtractor.isATVIntent(intent);
        boolean isExternalIntent = !isRestartIntent && !isATVIntent && !viewManager.isTopViewVisible();

        viewManager.enablePlayerOnlyMode((isATVIntent && GeneralData.instance(getContext()).isReturnToLauncherEnabled()) || isExternalIntent);
    }

    private void updateBadgeIcon() {
        BrowseView browseView = BrowsePresenter.instance(getContext()).getView();

        if (browseView != null) {
            browseView.updateBadge();
        }
    }
}
