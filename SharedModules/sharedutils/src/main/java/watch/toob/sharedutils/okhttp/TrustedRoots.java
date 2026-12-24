package watch.toob.sharedutils.okhttp;

import android.content.Context;
import android.os.Build.VERSION;
import android.util.Base64;

import watch.toob.sharedutils.R;
import watch.toob.sharedutils.mylogger.Log;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Arrays;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

import okhttp3.OkHttpClient;

public final class TrustedRoots {
    private static final String TAG = TrustedRoots.class.getSimpleName();
    private static final int LAST_OUTDATED_SDK = 24;
    private static final String CERTIFICATE_BEGIN = "-----BEGIN CERTIFICATE-----";
    private static final String CERTIFICATE_END = "-----END CERTIFICATE-----";
    private static X509TrustManager sTrustManager;
    private static SSLSocketFactory sSocketFactory;

    private TrustedRoots() {

    }

    public static synchronized void install(Context context) {
        if (VERSION.SDK_INT > LAST_OUTDATED_SDK || sSocketFactory != null) {
            return;
        }

        try {
            X509TrustManager trustManager = new ExtendedRootsTrustManager(context.getApplicationContext(), createTrustManager(null));
            SSLContext sslContext = SSLContext.getInstance("TLSv1.2");
            sslContext.init(null, new TrustManager[] {trustManager}, null);
            SSLSocketFactory socketFactory = new Tls12SocketFactory(sslContext.getSocketFactory());

            HttpsURLConnection.setDefaultSSLSocketFactory(socketFactory);
            sTrustManager = trustManager;
            sSocketFactory = socketFactory;
        } catch (GeneralSecurityException | RuntimeException e) {
            Log.e(TAG, "Can't extend trusted roots: " + e);
        }
    }

    static synchronized void apply(OkHttpClient.Builder builder) {
        if (sSocketFactory != null) {
            builder.sslSocketFactory(sSocketFactory, sTrustManager);
        }
    }

    private static X509TrustManager createTrustManager(KeyStore keyStore) throws GeneralSecurityException {
        TrustManagerFactory factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        factory.init(keyStore);

        for (TrustManager trustManager : factory.getTrustManagers()) {
            if (trustManager instanceof X509TrustManager) {
                return (X509TrustManager) trustManager;
            }
        }

        throw new GeneralSecurityException("No X509TrustManager");
    }

    private static KeyStore readBundledRoots(Context context) throws GeneralSecurityException, IOException {
        KeyStore keyStore = KeyStore.getInstance(KeyStore.getDefaultType());
        keyStore.load(null, null);
        CertificateFactory certificateFactory = CertificateFactory.getInstance("X.509");

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                context.getResources().openRawResource(R.raw.toob_root_certificates), "US-ASCII"))) {
            StringBuilder body = new StringBuilder();
            int index = 0;
            String line;

            while ((line = reader.readLine()) != null) {
                if (line.startsWith(CERTIFICATE_BEGIN)) {
                    body.setLength(0);
                } else if (line.startsWith(CERTIFICATE_END)) {
                    addRoot(keyStore, certificateFactory, "root" + index++, body.toString());
                } else {
                    body.append(line);
                }
            }
        }

        return keyStore;
    }

    private static void addRoot(KeyStore keyStore, CertificateFactory certificateFactory, String alias, String body) {
        try {
            Certificate certificate = certificateFactory.generateCertificate(new ByteArrayInputStream(Base64.decode(body, Base64.DEFAULT)));
            keyStore.setCertificateEntry(alias, certificate);
        } catch (GeneralSecurityException | RuntimeException e) {
            Log.w(TAG, "Skipping " + alias + ": " + e);
        }
    }

    private static final class ExtendedRootsTrustManager implements X509TrustManager {
        private final Context mContext;
        private final X509TrustManager mSystem;
        private X509TrustManager mBundled;

        ExtendedRootsTrustManager(Context context, X509TrustManager system) {
            mContext = context;
            mSystem = system;
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            mSystem.checkClientTrusted(chain, authType);
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            try {
                mSystem.checkServerTrusted(chain, authType);
            } catch (CertificateException systemError) {
                try {
                    getBundled().checkServerTrusted(chain, authType);
                } catch (GeneralSecurityException | IOException bundledError) {
                    throw systemError;
                }
            }
        }

        @Override
        public X509Certificate[] getAcceptedIssuers() {
            X509Certificate[] system = mSystem.getAcceptedIssuers();

            try {
                X509Certificate[] bundled = getBundled().getAcceptedIssuers();
                X509Certificate[] all = Arrays.copyOf(system, system.length + bundled.length);
                System.arraycopy(bundled, 0, all, system.length, bundled.length);
                return all;
            } catch (GeneralSecurityException | IOException e) {
                return system;
            }
        }

        private synchronized X509TrustManager getBundled() throws GeneralSecurityException, IOException {
            if (mBundled == null) {
                mBundled = createTrustManager(readBundledRoots(mContext));
            }

            return mBundled;
        }
    }
}
