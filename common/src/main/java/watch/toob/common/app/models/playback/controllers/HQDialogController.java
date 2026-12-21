package watch.toob.common.app.models.playback.controllers;

import watch.toob.sharedutils.helpers.MessageHelpers;
import watch.toob.common.R;
import watch.toob.common.app.models.playback.BasePlayerController;
import watch.toob.common.app.models.playback.ui.OptionCategory;
import watch.toob.common.app.models.playback.ui.OptionItem;
import watch.toob.common.app.models.playback.ui.UiOptionItem;
import watch.toob.common.app.presenters.AppDialogPresenter;
import watch.toob.common.exoplayer.selector.ExoFormatItem;
import watch.toob.common.exoplayer.selector.FormatItem;
import watch.toob.common.utils.AppDialogUtil;

import com.google.android.exoplayer2.Format;
import watch.toob.common.exoplayer.selector.TrackSelectorUtil;
import watch.toob.common.exoplayer.selector.AudioLanguageLearner;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class HQDialogController extends BasePlayerController {
    private static final String TAG = HQDialogController.class.getSimpleName();
    private static final int VIDEO_FORMATS_ID = 132;
    private static final int AUDIO_FORMATS_ID = 133;
    private final Map<Integer, OptionCategory> mCategories = new LinkedHashMap<>();
    private final Map<Integer, OptionCategory> mCategoriesInt = new LinkedHashMap<>();
    private final Set<Runnable> mHideListeners = new HashSet<>();
    private AppDialogPresenter mAppDialogPresenter;

    @Override
    public void onInit() {
        mAppDialogPresenter = AppDialogPresenter.instance(getContext());
    }

    @Override
    public void onViewResumed() {
    }

    @Override
    public void onButtonClicked(int buttonId, int buttonState) {
        if (buttonId == R.id.lb_control_high_quality) {
            onQualityClicked();
        }
    }

    @Override
    public void onButtonLongClicked(int buttonId, int buttonState) {
        if (buttonId == R.id.lb_control_high_quality) {
            onHighQualityClicked();
        }
    }

    private static final class QualityEntry {
        final int lines;
        final int fps;
        FormatItem item;
        int rank;

        QualityEntry(int lines, int fps) {
            this.lines = lines;
            this.fps = fps;
        }
    }

    private void onQualityClicked() {
        if (getPlayer() == null) {
            return;
        }

        List<FormatItem> formats = getPlayer().getVideoFormats();
        if (formats == null || formats.isEmpty()) {
            onHighQualityClicked();
            return;
        }

        fitVideoIntoDialog();

        Map<String, QualityEntry> groups = new LinkedHashMap<>();
        for (FormatItem item : formats) {
            if (item == null || item.isDefault() || item.getHeight() <= 0 || item.getWidth() <= 0) {
                continue;
            }
            int lines = qualityLines(item);
            int fps = Math.round(item.getFrameRate());
            String key = lines + "p" + (fps > 30 ? fps : 0);
            QualityEntry entry = groups.get(key);
            if (entry == null) {
                entry = new QualityEntry(lines, fps > 30 ? fps : 0);
                groups.put(key, entry);
            }
            int rank = codecRank(item);
            if (entry.item == null || rank > entry.rank) {
                entry.item = item;
                entry.rank = rank;
            }
        }

        List<QualityEntry> entries = new ArrayList<>(groups.values());
        entries.sort((a, b) -> a.lines != b.lines ? Integer.compare(b.lines, a.lines) : Integer.compare(b.fps, a.fps));

        FormatItem stored = getPlayerData().getFormat(FormatItem.TYPE_VIDEO);
        FormatItem auto = getPlayerData().getDefaultVideoFormat();
        boolean isAuto = stored == null || stored.isPreset() || stored.equals(auto) || stored.equals(FormatItem.VIDEO_AUTO);
        FormatItem playing = getPlayer().getVideoFormat();
        QualityEntry playingEntry = null;
        if (playing != null && playing.getHeight() > 0) {
            int lines = qualityLines(playing);
            int fps = Math.round(playing.getFrameRate());
            playingEntry = groups.get(lines + "p" + (fps > 30 ? fps : 0));
        }

        List<OptionItem> options = new ArrayList<>();
        options.add(UiOptionItem.from(
                getContext().getString(R.string.toob_quality_auto),
                playingEntry != null ? getContext().getString(R.string.toob_quality_now, label(playingEntry)) : null,
                option -> selectAuto(auto),
                isAuto));
        for (QualityEntry entry : entries) {
            boolean selected = !isAuto && entry == playingEntry;
            options.add(UiOptionItem.from(label(entry), badge(entry), option -> selectQuality(entry.item), selected));
        }

        mAppDialogPresenter.appendCategory(OptionCategory.from(
                VIDEO_FORMATS_ID, OptionCategory.TYPE_RADIO_LIST, getContext().getString(R.string.toob_quality), options));
        mAppDialogPresenter.showDialog(getContext().getString(R.string.toob_quality), this::onDialogHide);
    }

    public static int qualityLines(FormatItem item) {
        if (item instanceof ExoFormatItem && ((ExoFormatItem) item).getTrack() != null) {
            Format format = ((ExoFormatItem) item).getTrack().format;
            if (format != null && format.width >= format.height && format.height > 0) {
                int real = TrackSelectorUtil.getRealHeight(format);
                if (real > 0) {
                    return real;
                }
            }
        }
        return Math.min(item.getWidth(), item.getHeight());
    }

    public static String qualityLabel(FormatItem item) {
        if (item == null || item.getWidth() <= 0 || item.getHeight() <= 0) {
            return null;
        }
        int fps = Math.round(item.getFrameRate());
        return qualityLines(item) + "p" + (fps > 30 ? String.valueOf(fps) : "");
    }

    public static List<String> videoBadges(List<FormatItem> formats) {
        List<String> result = new ArrayList<>();
        if (formats == null) {
            return result;
        }
        int maxLines = 0;
        boolean hdr = false;
        for (FormatItem item : formats) {
            if (item == null || item.getWidth() <= 0 || item.getHeight() <= 0) {
                continue;
            }
            maxLines = Math.max(maxLines, qualityLines(item));
            if (item instanceof ExoFormatItem && ((ExoFormatItem) item).getTrack() != null) {
                Format format = ((ExoFormatItem) item).getTrack().format;
                if (format != null && TrackSelectorUtil.isHdrFormat(format)) {
                    hdr = true;
                }
            }
        }
        String res = maxLines >= 4320 ? "8K" : maxLines >= 2160 ? "4K" : maxLines >= 1440 ? "2K" : maxLines >= 720 ? "HD" : null;
        if (res != null) {
            result.add(res);
        }
        if (hdr) {
            result.add("HDR");
        }
        return result;
    }

    private static String label(QualityEntry entry) {
        return entry.lines + "p" + (entry.fps > 0 ? entry.fps : "");
    }

    private static String badge(QualityEntry entry) {
        if (entry.lines >= 2160) return "4K";
        if (entry.lines >= 1440) return "2K";
        if (entry.lines >= 1080) return "Full HD";
        if (entry.lines >= 720) return "HD";
        return null;
    }

    private static int codecRank(FormatItem item) {
        String codecs = "";
        boolean hdr = false;
        if (item instanceof ExoFormatItem && ((ExoFormatItem) item).getTrack() != null) {
            Format format = ((ExoFormatItem) item).getTrack().format;
            if (format != null) {
                codecs = format.codecs != null ? format.codecs.toLowerCase(Locale.ROOT) : "";
                hdr = TrackSelectorUtil.isHdrFormat(format);
            }
        }
        int rank = codecs.startsWith("vp9") || codecs.startsWith("vp09") ? 3 : codecs.startsWith("av01") ? 2 : codecs.startsWith("avc") ? 1 : 0;
        return hdr ? rank : rank + 10;
    }

    private void selectAuto(FormatItem auto) {
        if (getPlayer() == null) {
            return;
        }
        getPlayerData().setFormat(auto);
        getPlayer().setFormat(auto);
        afterQualityChosen();
    }

    private void selectQuality(FormatItem item) {
        if (getPlayer() == null || item == null) {
            return;
        }
        getPlayerData().setFormat(item);
        getPlayer().setFormat(item);
        afterQualityChosen();
    }

    private void afterQualityChosen() {
        if (getPlayer() != null && !getPlayer().containsMedia()) {
            getPlayer().reloadPlayback();
        }
        mAppDialogPresenter.closeDialog();
    }

    private void onHighQualityClicked() {
        fitVideoIntoDialog();

        addQualityCategories();
        addAudioLanguage();
        addPresetsCategory();
        addVideoZoomCategory();
        addNetworkEngine();
        addVideoBufferCategory();
        addAudioDelayCategory();
        addPitchEffectCategory();
        addSleepTimerCategory();

        appendOptions(mCategoriesInt);
        appendOptions(mCategories);

        mAppDialogPresenter.showDialog(getContext().getString(R.string.playback_settings), this::onDialogHide);
    }

    private void addQualityCategories() {
        if (getPlayer() == null) {
            return;
        }

        List<FormatItem> videoFormats = getPlayer().getVideoFormats();
        String videoFormatsTitle = getContext().getString(R.string.title_video_formats);

        List<FormatItem> audioFormats = getPlayer().getAudioFormats();
        String audioFormatsTitle = getContext().getString(R.string.title_audio_formats);

        addCategoryInt(OptionCategory.from(
                VIDEO_FORMATS_ID,
                OptionCategory.TYPE_RADIO_LIST,
                videoFormatsTitle,
                withoutDuplicates(UiOptionItem.from(videoFormats, this::selectFormatOption, getContext().getString(R.string.toob_video_off)))));
        addCategoryInt(OptionCategory.from(
                AUDIO_FORMATS_ID,
                OptionCategory.TYPE_RADIO_LIST,
                audioFormatsTitle,
                withoutDuplicates(UiOptionItem.from(audioFormats, this::selectFormatOption, getContext().getString(R.string.toob_audio_off)))));
    }

    private static List<OptionItem> withoutDuplicates(List<OptionItem> options) {
        if (options == null) {
            return null;
        }
        Map<String, OptionItem> byTitle = new LinkedHashMap<>();
        for (OptionItem option : options) {
            if (option == null) {
                continue;
            }
            String key = String.valueOf(option.getTitle());
            OptionItem known = byTitle.get(key);
            if (known == null || (!known.isSelected() && option.isSelected())) {
                byTitle.put(key, option);
            }
        }
        return new ArrayList<>(byTitle.values());
    }

    private void selectFormatOption(OptionItem option) {
        if (getPlayer() == null) {
            return;
        }

        FormatItem formatItem = UiOptionItem.toFormat(option);
        if (formatItem != null && formatItem.getType() == FormatItem.TYPE_AUDIO) {
            AudioLanguageLearner.instance(getContext()).onManualChoice(formatItem.getLanguage());
        }
        getPlayer().setFormat(formatItem);
        persistFormat(formatItem);

        if (getPlayerData().getFormat(formatItem.getType()).isPreset()) {
            MessageHelpers.showMessage(getContext(), R.string.video_preset_enabled);
        }

        if (!getPlayer().containsMedia()) {
            getPlayer().reloadPlayback();
        }

        if (formatItem.getType() == FormatItem.TYPE_VIDEO) {
            getPlayer().showOverlay(false);
        }
    }

    private void persistFormat(FormatItem formatItem) {
        if (formatItem.getType() == FormatItem.TYPE_VIDEO) {
            if (!getPlayerData().getFormat(FormatItem.TYPE_VIDEO).isPreset()) {
                getPlayerData().setFormat(formatItem);
            } else {
                getPlayerData().setTempVideoFormat(formatItem);
            }
        } else {
            getPlayerData().setFormat(formatItem);
        }
    }

    private void addVideoBufferCategory() {
        if (getPlayer() == null) {
            return;
        }
        addCategoryInt(AppDialogUtil.createVideoBufferCategory(getContext(),
                () -> getPlayer().restartEngine()));
    }

    private void addAudioDelayCategory() {
        if (getPlayer() == null) {
            return;
        }
        addCategoryInt(AppDialogUtil.createAudioDelayCategory(getContext(),
                () -> getPlayer().restartEngine()));
    }

    private void addPitchEffectCategory() {
        addCategoryInt(AppDialogUtil.createPitchEffectCategory(getContext()));
    }

    private void addSleepTimerCategory() {
        addCategoryInt(AppDialogUtil.createSleepTimerCategory(getContext()));
    }

    private void addAudioLanguage() {
        if (getPlayer() == null) {
            return;
        }
        addCategoryInt(AppDialogUtil.createAudioLanguageCategory(getContext(),
                () -> getPlayer().restartEngine()));
    }

    private void addNetworkEngine() {
        if (getPlayer() == null) {
            return;
        }
        addCategoryInt(AppDialogUtil.createNetworkEngineCategory(getContext(),
                () -> getPlayer().restartEngine()));
    }

    private void onDialogHide() {

        for (Runnable listener : mHideListeners) {
            listener.run();
        }

        mHideListeners.clear();
        mCategories.clear();
        mCategoriesInt.clear();
    }

    private void addPresetsCategory() {
        addCategoryInt(AppDialogUtil.createVideoPresetsCategory(
                getContext(), () -> {
                    if (getPlayer() == null) {
                        return;
                    }

                    FormatItem format = getPlayerData().getFormat(FormatItem.TYPE_VIDEO);
                    getPlayer().setFormat(format);

                    if (!getPlayer().containsMedia()) {
                        getPlayer().reloadPlayback();
                    }

                    getPlayer().showOverlay(false);
                }
        ));
    }

    private void addVideoZoomCategory() {
        if (getPlayer() == null) {
            return;
        }

        addCategoryInt(AppDialogUtil.createVideoZoomCategory(
                getContext(), () -> {
                    getPlayer().setResizeMode(getPlayerData().getResizeMode());
                    getPlayer().setZoomPercents(getPlayerData().getZoomPercents());

                    getPlayer().showOverlay(false);
                }));
    }

    private void removeCategoryInt(int id) {
        mCategoriesInt.remove(id);
    }

    private void addCategoryInt(OptionCategory category) {
        mCategoriesInt.put(category.id, category);
    }

    public void removeCategory(int id) {
        mCategories.remove(id);
    }

    public void addCategory(OptionCategory category) {
        mCategories.put(category.id, category);
    }

    public void addOnDialogHide(Runnable listener) {
        mHideListeners.add(listener);
    }

    public void removeOnDialogHide(Runnable listener) {
        mHideListeners.remove(listener);
    }

    private void appendOptions(Map<Integer, OptionCategory> categories) {
        for (OptionCategory category : categories.values()) {
            mAppDialogPresenter.appendCategory(category);
        }
    }
}
