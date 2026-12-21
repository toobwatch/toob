package watch.toob.common.autoframerate.internal;

import android.os.Parcel;
import android.os.Parcelable;

public class DisplayHolder {

    public Mode getModeInstance(int modeId,int width,int height,float refreshRate){
        return new Mode(modeId,width,height,refreshRate);
    }

    public static class Mode implements Parcelable, Comparable<Mode> {

        private int mModeId;
        private int mHeight;
        private int mWidth;
        private float mRefreshRate;

        public Mode(int mModeId,int mWidth, int mHeight, float refreshRate){
            this.mModeId = mModeId;
            this.mWidth = mWidth;
            this.mHeight = (mHeight);
            this.mRefreshRate = (refreshRate);
        }
        public int getModeId(){
            return mModeId;
        }

        public int getPhysicalHeight(){
            return mHeight;
        }

        public int getPhysicalWidth() {
            return mWidth;
        }

        public float getRefreshRate() {
            return mRefreshRate;

        }

        @Override
        public int hashCode() {
            final int prime = 31;
            int result = 1;
            result = prime * result + mModeId;
            result = prime * result + mHeight;
            result = prime * result + mWidth;
            result = prime * result + Float.floatToIntBits(mRefreshRate);
            return result;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj)
                return true;
            if (obj == null)
                return false;
            if (getClass() != obj.getClass())
                return false;
            Mode other = (Mode) obj;
            if (mModeId != other.mModeId)
                return false;
            if (mHeight != other.mHeight)
                return false;
            if (mWidth != other.mWidth)
                return false;
            if (Float.floatToIntBits(mRefreshRate) != Float.floatToIntBits(other.mRefreshRate))
                return false;
            return true;
        }

        public boolean matches(int width, int height, float refreshRate) {
            return mWidth == width &&
                    mHeight == height &&
                    Float.floatToIntBits(mRefreshRate) == Float.floatToIntBits(refreshRate);
        }

        @Override
        public String toString() {
            return "Mode [mModeId=" + mModeId + ", mHeight=" + mHeight + ", mWidth=" + mWidth
                    + ", mRefreshRate=" + mRefreshRate + "]";
        }
        @Override
        public int describeContents() {
            return 0;
        }

        private Mode(Parcel in) {
            this(in.readInt(), in.readInt(), in.readInt(), in.readFloat());
        }

        @Override
        public void writeToParcel(Parcel out, int parcelableFlags) {
            out.writeInt(mModeId);
            out.writeInt(mWidth);
            out.writeInt(mHeight);
            out.writeFloat(mRefreshRate);
        }

        @SuppressWarnings("hiding")
        public static final Creator<Mode> CREATOR
                = new Creator<Mode>() {
            @Override
            public Mode createFromParcel(Parcel in) {
                return new Mode(in);
            }

            @Override
            public Mode[] newArray(int size) {
                return new Mode[size];
            }
        };

        @Override
        public int compareTo(Mode o) {
            if (getPhysicalWidth() == o.getPhysicalWidth()) {
                return (int) ((o.getRefreshRate() * 1_000) - (getRefreshRate() * 1_000));
            }

            return o.getPhysicalWidth() - getPhysicalWidth();
        }
    }
}
