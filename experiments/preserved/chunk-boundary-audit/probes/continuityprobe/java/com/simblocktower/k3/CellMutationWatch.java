package com.simblocktower.k3;

/** Single exact cell witness for one disposable diagnostic fixture, not a production index. */
public record CellMutationWatch(int x,int y,int z,MutationEpoch epoch) {
    public CellMutationWatch {
        if(x<0||x>15||y<0||y>15||z<0||z>15||epoch==null)throw new IllegalArgumentException("cell witness");
    }
    public boolean matches(int a,int b,int c){return x==a&&y==b&&z==c;}
    public void begin(int a,int b,int c){if(matches(a,b,c))epoch.begin();}
    public void end(int a,int b,int c){if(matches(a,b,c))epoch.end();}
}
