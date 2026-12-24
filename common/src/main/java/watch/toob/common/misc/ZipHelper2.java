package watch.toob.common.misc;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public class ZipHelper2 {
    private static final int MAX_ENTRIES = 10_000;

    public static void zipDirectory(File sourceDir, File zipFile) {
        zipDirectory(sourceDir, zipFile, sourceDir.getName() + "/");
    }

    public static void zipDirectory(File sourceDir, File zipFile, String rootPath) {
        try {
            ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zipFile));
            zipFileRecursive(zos, sourceDir, rootPath);
            zos.close();
        } catch (Exception e) { e.printStackTrace(); }
    }

    private static void zipFileRecursive(ZipOutputStream zos, File file, String base) throws Exception {
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    zipFileRecursive(zos, child, base + child.getName() + "/");
                }
            }
        } else {
            FileInputStream fis = new FileInputStream(file);
            zos.putNextEntry(new ZipEntry(base.substring(0, base.length() -1)));
            byte[] buf = new byte[8192];
            int len;
            while ((len = fis.read(buf)) > 0) zos.write(buf, 0, len);
            fis.close();
            zos.closeEntry();
        }
    }

    public static void unzip(File zipFile, File targetRoot, long maxBytes) throws IOException {
        int expectedEntries;

        try (ZipFile zip = new ZipFile(zipFile)) {
            expectedEntries = zip.size();
        }

        if (expectedEntries == 0 || expectedEntries > MAX_ENTRIES) {
            throw new IOException("Unexpected number of files: " + expectedEntries);
        }

        String canonicalRoot = targetRoot.getCanonicalPath() + File.separator;
        byte[] buffer = new byte[8192];
        long totalBytes = 0;
        int entries = 0;

        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(zipFile))) {
            ZipEntry entry;

            while ((entry = zis.getNextEntry()) != null) {
                if (++entries > expectedEntries) {
                    throw new IOException("Too many files");
                }

                File out = new File(targetRoot, entry.getName());

                if (!(out.getCanonicalPath() + File.separator).startsWith(canonicalRoot)) {
                    throw new IOException("Blocked a path outside of the target folder");
                }

                if (entry.isDirectory()) {
                    BackupFiles.makeDir(out);
                } else {
                    BackupFiles.makeDir(out.getParentFile());

                    try (FileOutputStream fos = new FileOutputStream(out)) {
                        int len;

                        while ((len = zis.read(buffer)) > 0) {
                            totalBytes += len;

                            if (totalBytes > maxBytes) {
                                throw new IOException("Unpacked files are too large");
                            }

                            fos.write(buffer, 0, len);
                        }
                    }
                }

                zis.closeEntry();
            }
        } catch (IllegalArgumentException e) {
            throw new IOException(e);
        }

        if (entries != expectedEntries) {
            throw new IOException("Some files are missing");
        }
    }

    public static boolean hasRootDir(File zipFile, String rootDir) {
        boolean result = false;

        try {
            ZipInputStream zis = new ZipInputStream(new FileInputStream(zipFile));
            ZipEntry entry;

            String prefix = rootDir + "/";

            while ((entry = zis.getNextEntry()) != null) {
                if (entry.getName().startsWith(prefix)) {
                    zis.closeEntry();
                    result = true;
                    break;
                }
                zis.closeEntry();
            }
            zis.close();
        } catch (Exception e) { e.printStackTrace(); }

        return result;
    }
}
