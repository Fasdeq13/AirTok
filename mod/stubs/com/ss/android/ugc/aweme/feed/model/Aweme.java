package com.ss.android.ugc.aweme.feed.model;

import com.ss.android.ugc.aweme.music.model.Music;
import com.ss.android.ugc.aweme.profile.model.User;
import java.util.List;

public class Aweme {
    public String getAid() { return ""; }
    public int getAwemeType() { return 0; }
    public boolean isAd() { return false; }
    public Object getAwemeRawAd() { return null; }
    public boolean isWithPromotionalMusic() { return false; }
    public Object getPhotoModeImageInfo() { return null; }
    public boolean isLiveReplay() { return false; }
    public long getLiveId() { return 0L; }
    public long getCreateTime() { return 0L; }
    public String getDesc() { return ""; }
    public void setDesc(String desc) {}
    public User getAuthor() { return null; }
    public Music getMusic() { return null; }
    public Video getVideo() { return null; }
    public List<?> getTextExtra() { return null; }
}
