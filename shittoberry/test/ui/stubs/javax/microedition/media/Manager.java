package javax.microedition.media;
// stand-in MMAPI for the desktop running check: players do nothing, every start is logged
// (LOG: text; CLIPS: {start ms, data bytes, rate, |first sample|, |last sample|, peak, loops})
public class Manager { public static java.util.Vector LOG=new java.util.Vector(); public static java.util.Vector CLIPS=new java.util.Vector();
 public static Player createPlayer(java.io.InputStream in,String t) throws Exception{ final int n=in.available(); final byte[] b=new byte[n]; int r=0; while(r<n){int c=in.read(b,r,n-r); if(c<0)break; r+=c;}
  return new Player(){ int loops=1; public void realize(){} public void prefetch(){} public void start(){ LOG.addElement("start "+n+" bytes loop="+loops); CLIPS.addElement(info(b,loops)); } public void stop(){} public void close(){} public void deallocate(){} public void setLoopCount(int c){loops=c;} public Control getControl(String s){return new javax.microedition.media.control.VolumeControl(){public int setLevel(int l){return l;}};} public int getState(){return STARTED;} public long setMediaTime(long t){return t;} public void addPlayerListener(PlayerListener l){} }; }
 static long[] info(byte[] b,int loops){ long now=System.currentTimeMillis(); if(b.length<46||b[0]!='R') return new long[]{now,b.length,0,0,0,0,loops};
  int rate=(b[24]&255)|((b[25]&255)<<8)|((b[26]&255)<<16); int d=44, ns=(b.length-d)/2; int pk=0;
  for(int i=0;i<ns;i++){ int s=(short)((b[d+2*i]&255)|(b[d+2*i+1]<<8)); pk=Math.max(pk,Math.abs(s)); }
  int f=Math.abs((short)((b[d]&255)|(b[d+1]<<8))), l=Math.abs((short)((b[d+2*ns-2]&255)|(b[d+2*ns-1]<<8)));
  return new long[]{now,b.length-d,rate,f,l,pk,loops}; }
 public static String[] getSupportedContentTypes(String p){return new String[]{"audio/x-wav","audio/midi"};} public static void playTone(int n,int d,int v){} }
