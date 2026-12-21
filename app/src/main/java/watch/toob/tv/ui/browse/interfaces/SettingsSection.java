package watch.toob.tv.ui.browse.interfaces;

import watch.toob.common.app.models.data.SettingsGroup;

public interface SettingsSection extends Section {
    void update(SettingsGroup items);
}
