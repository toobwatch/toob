package watch.toob.youtubeapi.playlist;

import watch.toob.mediaserviceinterfaces.data.PlaylistInfo;
import watch.toob.youtubeapi.actions.models.ActionResult;
import watch.toob.googlecommon.common.helpers.RetrofitHelper;
import watch.toob.youtubeapi.playlist.impl.YouTubePlaylistInfo;
import watch.toob.youtubeapi.playlist.models.PlaylistsResult;

import java.util.List;

import retrofit2.Call;
import retrofit2.Response;

public class PlaylistService {
    private final PlaylistApi mPlaylistManager;

    public PlaylistService() {
        mPlaylistManager = RetrofitHelper.create(PlaylistApi.class);
    }

    public List<PlaylistInfo> getPlaylistsInfo(String videoId) {
        Call<PlaylistsResult> wrapper =
                mPlaylistManager.getPlaylistsInfo(PlaylistApiHelper.getPlaylistsInfoQuery(videoId));

        return YouTubePlaylistInfo.from(RetrofitHelper.get(wrapper));
    }

    public void addToPlaylist(String playlistId, String videoId) {
        Call<ActionResult> wrapper =
                mPlaylistManager.editPlaylist(PlaylistApiHelper.getAddToPlaylistQuery(playlistId, videoId));

        RetrofitHelper.get(wrapper);
    }

    public void removeFromPlaylist(String playlistId, String videoId) {
        Call<ActionResult> wrapper =
                mPlaylistManager.editPlaylist(PlaylistApiHelper.getRemoveFromPlaylistsQuery(playlistId, videoId));

        RetrofitHelper.get(wrapper);
    }

    public void renamePlaylist(String playlistId, String newName) {
        Call<ActionResult> wrapper =
                mPlaylistManager.editPlaylist(PlaylistApiHelper.getRenamePlaylistsQuery(playlistId, newName));

        RetrofitHelper.getWithErrors(wrapper);
    }

    public void setPlaylistOrder(String playlistId, int playlistOrder) {
        Call<ActionResult> wrapper =
                mPlaylistManager.editPlaylist(PlaylistApiHelper.getPlaylistOrderQuery(playlistId, playlistOrder));

        RetrofitHelper.getWithErrors(wrapper);
    }

    public void savePlaylist(String playlistId) {
        Call<ActionResult> wrapper =
                mPlaylistManager.saveForeignPlaylist(PlaylistApiHelper.getSaveRemoveForeignPlaylistQuery(playlistId));

        RetrofitHelper.getWithErrors(wrapper);
    }

    public void removePlaylist(String playlistId) {
        if (playlistId.length() < 5) {
            throw new IllegalStateException("Built-in playlists cannot be removed");
        }

        try {
            removeForeignPlaylist(playlistId);
        } catch (IllegalStateException e) {
            removeUserPlaylist(playlistId);
        }
    }

    private void removeForeignPlaylist(String playlistId) {
        Call<ActionResult> removeWrapper =
                mPlaylistManager.removeForeignPlaylist(PlaylistApiHelper.getSaveRemoveForeignPlaylistQuery(playlistId));
        RetrofitHelper.getWithErrors(removeWrapper);
    }

    private void removeUserPlaylist(String playlistId) {
        Call<ActionResult> deleteWrapper =
                mPlaylistManager.removePlaylist(PlaylistApiHelper.getRemovePlaylistQuery(playlistId));
        RetrofitHelper.getWithErrors(deleteWrapper);
    }

    public void createPlaylist(String playlistName, String videoId) {
        Call<ActionResult> wrapper =
                mPlaylistManager.createPlaylist(PlaylistApiHelper.getCreatePlaylistQuery(playlistName, videoId));

        Response<ActionResult> response = RetrofitHelper.getResponse(wrapper);

        if (response == null || !response.isSuccessful()) {
            throw new IllegalStateException("Can't create playlist: " + (response != null ? response.code() : "no response"));
        }
    }
}
