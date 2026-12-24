package watch.toob.tv.util;

import android.content.Context;

import com.bumptech.glide.GlideBuilder;
import com.bumptech.glide.annotation.GlideModule;
import com.bumptech.glide.load.engine.cache.InternalCacheDiskCacheFactory;
import com.bumptech.glide.module.AppGlideModule;

import java.io.File;

@GlideModule
public class GlideCachingModule extends AppGlideModule {
    private static final long MAX_CACHE_SIZE = 100 * 1024 * 1024;
    private static final long MIN_CACHE_SIZE = 10 * 1024 * 1024;
    private static final int FREE_SPACE_DIVIDER = 10;

    @Override
    public void applyOptions(Context context, GlideBuilder builder) {

        builder.setDiskCache(() -> new InternalCacheDiskCacheFactory(context, getCacheSize(context)).build());
    }

    private static long getCacheSize(Context context) {
        File cacheDir = context.getCacheDir();
        long freeSpace = cacheDir != null ? cacheDir.getUsableSpace() : 0;

        return Math.max(MIN_CACHE_SIZE, Math.min(MAX_CACHE_SIZE, freeSpace / FREE_SPACE_DIVIDER));
    }
}
