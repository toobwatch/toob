package watch.toob.common.app.views;

import watch.toob.common.app.models.data.SettingsGroup;
import watch.toob.common.app.models.data.Video;
import watch.toob.common.app.models.errors.ErrorFragmentData;
import watch.toob.common.app.models.data.BrowseSection;
import watch.toob.common.app.models.data.VideoGroup;

public interface BrowseView {
    void addSection(int index, BrowseSection section);
    void removeSection(BrowseSection category);
    void removeAllSections();
    void selectSection(int index, boolean focusOnContent);
    void updateSection(VideoGroup group);
    void updateSection(SettingsGroup group);
    void clearSection(BrowseSection section);
    void selectSectionItem(int index);
    void selectSectionItem(Video item);
    void showError(ErrorFragmentData data);
    void showProgressBar(boolean show);
    boolean isProgressBarShowing();
    void focusOnContent();
    boolean isEmpty();
    void updateBadge();
}
