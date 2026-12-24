package watch.toob.mediaserviceinterfaces;

import android.net.Uri;

import watch.toob.mediaserviceinterfaces.data.ItemGroup;
import watch.toob.mediaserviceinterfaces.data.ItemGroup.Item;

import java.io.File;
import java.util.List;
import io.reactivex.Observable;

public interface ChannelGroupService {
    List<ItemGroup> getChannelGroups();
    void addChannelGroup(ItemGroup group);
    void removeChannelGroup(ItemGroup group);
    ItemGroup createChannelGroup(String title, String iconUrl, List<Item> channels);
    void renameChannelGroup(ItemGroup channelGroup, String title);
    Item createChannel(String channelId, String title, String iconUrl);
    ItemGroup findChannelGroupById(String channelGroupId);
    ItemGroup findChannelGroupByTitle(String title);
    String[] findChannelIdsForGroup(String channelGroupId);
    Observable<List<ItemGroup>> importGroupsObserve(Uri uri);
    Observable<List<ItemGroup>> importGroupsObserve(File file);
    void exportData(String data);
    ItemGroup getSubscriptionGroup();
    void replaceSubscriptions(List<Item> channels);
    List<Item> getSignedOutSubscriptions();
    void setSignedOutSubscriptions(List<Item> channels);
    ItemGroup getNotificationGroup();
    void persistNow();
    boolean isEmpty();
}
