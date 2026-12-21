-keep class io.reactivex.Flowable
-keepclassmembers class okio.ByteString$Companion {
    <init>(...);
}
-keepclassmembers class watch.toob.common.prefs.common.DataSaverBase$$ExternalSyntheticLambda0 {
    <init>(...);
}
-keep class watch.toob.common.app.presenters.PlaybackPresenter
-keepclassmembers class io.reactivex.internal.operators.observable.ObservableFlatMap$MergeObserver {
    <init>(io.reactivex.Observer, io.reactivex.functions.Function, boolean, int, int);
}
-keepclassmembers class watch.toob.tv.ui.main.SplashActivity {
    <init>(...);
}
-keep class kotlin.ranges.RangesKt___RangesKt
-keep class kotlin.collections.builders.MapBuilder
-keep class kotlin.collections.builders.MapBuilder$Companion
-keep class org.conscrypt.Conscrypt$Version
-keep class kotlinx.coroutines.ExecutorCoroutineDispatcher
-keepclassmembers class watch.toob.tv.ui.browse.BrowseActivity {
    <init>(...);
    public void onCreate(android.os.Bundle);
}
-keepclassmembers class org.slf4j.LoggerFactory {
    public static org.slf4j.Logger getLogger(java.lang.Class);
}
-keepclassmembers class com.bumptech.glide.load.resource.bitmap.VideoDecoder {
    com.bumptech.glide.load.engine.bitmap_recycle.BitmapPool bitmapPool;
}
-keepclassmembers class com.bumptech.glide.Glide {
    <init>(...);
    void registerRequestManager(com.bumptech.glide.RequestManager);
}
-keepclassmembers class androidx.work.Logger {
    <clinit>(...);
    static java.lang.String tagWithPrefix(java.lang.String);
}
-keepclassmembers class androidx.leanback.widget.SearchOrbView {
    <init>(...);
}
-keepclassmembers class io.reactivex.plugins.RxJavaPlugins {
    static io.reactivex.Observable onAssembly(io.reactivex.Observable);
}
-keepclassmembers class androidx.core.content.ContextCompat {
    static int checkSelfPermission(android.content.Context, java.lang.String);
}
-keepclassmembers class androidx.work.WorkManager {
    static void initialize(android.content.Context, androidx.work.Configuration);
}
-keepclassmembers class watch.toob.youtubeapi.search.SearchTagStorage {
    <clinit>(...);
}
-keepclassmembers class androidx.leanback.widget.HorizontalGridView {
    <init>(...);
    android.graphics.LinearGradient mLowFadeShader;
}
-keepclassmembers class watch.toob.tv.ui.browse.video.MultipleRowsFragment$ItemViewClickedListener {
    <init>(...);
}
-keepclassmembers class watch.toob.youtubeapi.common.helpers.PostDataHelper {
    <clinit>(...);
    java.lang.String createQueryTV(java.lang.String);
}
-keepclassmembers class androidx.work.impl.utils.ForceStopRunnable {
    <init>(...);
}
-keepclassmembers class watch.toob.youtubeapi.channelgroups.ChannelGroupServiceImpl {
    <init>(...);
}
-keepclassmembers class androidx.leanback.widget.BrowseRowsFrameLayout {
    <init>(...);
}
-keepclassmembers class io.reactivex.android.schedulers.HandlerSaheduler {
    <init>(...);
}
-keepclassmembers class com.jayway.jsonpath.Configuration$ConfigurationBuilder {
    <init>(...);
    com.jayway.jsonpath.spi.mapper.MappingProvider mappingProvider;
    com.jayway.jsonpath.spi.json.JsonProvider jsonProvider;
}
-keepclassmembers class watch.toob.sharedutils.mylogger.Log {
    static void d(java.lang.String, java.lang.Object, java.lang.Object[]);
}
-keepclassmembers class watch.toob.youtubeapi.service.YouTubeServiceManager {
    <init>(...);
}
-keepclassmembers class watch.toob.tv.ui.widgets.vineyard.TagCardView {
    <init>(...);
    android.widget.TextView mTagNameText;
    android.widget.ImageView mResultImage;
}
-keepclassmembers class watch.toob.tv.ui.widgets.marqueetextviewcompat.MarqueeTextViewCompat {
    <init>(...);
}
-keepclassmembers class watch.toob.tv.ui.widgets.complexcardview.ComplexImageView {
    <init>(...);
    android.widget.ProgressBar mProgressBar;
    android.view.ViewGroup mProgressContainer;
    android.widget.FrameLayout mPreviewContainer;
}
-keepclassmembers class watch.toob.tv.ui.widgets.time.DateTimeView {
    <init>(...);
    boolean mIsDateEnabled;
    boolean mIsTimeEnabled;
}
-keepclassmembers class watch.toob.sharedutils.helpers.Helpers {
    java.lang.String ARRAY_DELIM;
    java.lang.String DATA_DELIM;
    java.lang.String LEGACY_ARRAY_DELIM;
    java.lang.Object findFirst(java.util.Collection, watch.toob.sharedutils.helpers.Helpers$Filter);
}
-keepclassmembers class com.google.android.exoplayer2.PlaybackParameters {
    <init>(...);
    float pitch;
}
-keepclassmembers class androidx.work.impl.constraints.trackers.Trackers {
    <init>(...);
}
-keepclassmembers class watch.toob.tv.ui.mod.leanback.misc.ProgressBarManager {
    <init>(...);
    android.view.View mProgressBarView;
}
-keepclassmembers class watch.toob.common.misc.MotherActivity {
    <init>(...);
}
-keepclassmembers class watch.toob.common.misc.TickleManager {
    <init>(...);
    watch.toob.common.misc.TickleManager sInstance;
}
-keepclassmembers class androidx.core.content.FileProvider {
    <init>(...);
    void attachInfo(android.content.Context, android.content.pm.ProviderInfo);
}
-keepclassmembers class androidx.core.view.LayoutInflaterCompat {
    void setFactory2(android.view.LayoutInflater, android.view.LayoutInflater$Factory2);
}
-keepclassmembers class androidx.leanback.widget.SearchBar {
    <init>(...);
}
-keepclassmembers class watch.toob.mediaserviceinterfaces.ServiceManager {
    <init>(...);
    watch.toob.mediaserviceinterfaces.MediaItemService getMediaItemService();
}
-keep class androidx.recyclerview.widget.RecyclerView
-keepclassmembers class androidx.recyclerview.widget.RecyclerView$Recycler {
    <init>(...);
}
-keepclassmembers class io.reactivex.disposables.CompositeDisposable {
    <init>(...);
}
-keepclassmembers class watch.toob.tv.ui.mod.leanback.misc.SeekBar {
    <init>(...);
    void onDraw(android.graphics.Canvas);
    int mKnobx;
    android.graphics.Paint mKnobPaint;
}
-keepclassmembers class okhttp3.OkHttpClient {
    <init>(...);
}
-keepclassmembers class watch.toob.common.utils.Utils {
    boolean isFormatSupported(watch.toob.common.exoplayer.selector.track.MediaTrack);
    boolean skipCronet();
}
-keepclassmembers class com.google.android.exoplayer2.video.VideoRendererEventListener {
    void onVideoDisabled(com.google.android.exoplayer2.decoder.DecoderCounters);
}
-keepclassmembers class watch.toob.common.app.models.search.MediaServiceSearchTagProvider {
    <init>(...);
    boolean mIgnoreEmptyQuery;
    watch.toob.mediaserviceinterfaces.ContentService mContentService;
}
-keepclassmembers class androidx.leanback.widget.GridLayoutManager {
    <init>(...);
}
-keepclassmembers class androidx.leanback.app.BaseRowSupportFragment {
    <init>(...);
    androidx.leanback.widget.VerticalGridView mVerticalGridView;
    androidx.leanback.widget.VerticalGridView getVerticalGridView();
}
-keepclassmembers class watch.toob.common.app.models.playback.controllers.VideoStateController {
    <init>(...);
}
-keepclassmembers class watch.toob.tv.ui.browse.BrowseSectionFragmentFactory {
    <init>(...);
}
-keepclassmembers class androidx.room.RoomDatabase {
    <init>(...);
    androidx.sqlite.db.SupportSQLiteDatabase mDatabase;
}
-keepclassmembers class androidx.core.app.NotificationCompatBuilder {
    <init>(...);
    java.util.List mActionExtrasList;
}
-keepclassmembers class android.view.View {
    <init>(...);
    void setZ(float);
}
-keepclassmembers class watch.toob.common.exoplayer.controller.ExoPlayerController {
    <init>(...);
    boolean containsMedia();
}
-keepclassmembers interface com.google.android.exoplayer2.Player$EventListener {
    void onPlaybackParametersChanged(com.google.android.exoplayer2.PlaybackParameters);
}
-keepclassmembers interface com.google.android.exoplayer2.Player {
    boolean isPlaying();
}
-keepclassmembers class watch.toob.sharedutils.locale.LocaleContextWrapper {
    public static android.content.Context wrap(android.content.Context, java.util.Locale, android.util.DisplayMetrics);
}
-keepclassmembers class kotlin.collections.ArraysKt___ArraysKt {
    public static java.lang.Object firstOrNull(java.lang.Object[]);
}

