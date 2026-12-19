// Long run of the real app (stand-in RIM / MMAPI): six phases of SEQ, each N seconds (default 300),
// with preset changes, PLAY / VOICES / BPM / MOVE, steering keys, Q + new root and page switches.
// Checks every clip: holes between steps, clicks at the edges, peaks, silence, timbre changed by
// the sequence, error messages, heap after GC. Run: sh test/ui/run-long.sh [seconds per phase]
import sg.*;
import java.lang.reflect.*;
import java.util.*;
public class LongRun {
  static SynthScreen s; static Method kc; static Field mf,pf,gf,sp;
  static void key(char c) throws Exception { kc.invoke(s,c,0,0); }
  static String pname() throws Exception { Field f=SynthScreen.class.getDeclaredField("preset"); f.setAccessible(true); return Synth.PRESET_NAMES[Math.min(f.getInt(s),Synth.PRESET_MAX)]; }
  static Object get(Field f) throws Exception { return f.get(s); }
  public static void main(String[] a) throws Exception {
    long PH = (a.length > 0 ? Long.parseLong(a[0]) : 300) * 1000;
    s=new SynthScreen(); kc=SynthScreen.class.getDeclaredMethod("keyChar",char.class,int.class,int.class); kc.setAccessible(true);
    mf=SynthScreen.class.getDeclaredField("msg"); mf.setAccessible(true); pf=SynthScreen.class.getDeclaredField("p"); pf.setAccessible(true);
    gf=SynthScreen.class.getDeclaredField("genOn"); gf.setAccessible(true); sp=SynthScreen.class.getDeclaredField("seqPage"); sp.setAccessible(true);
    Field so=SynthScreen.class.getDeclaredField("SYNTH_ORDER"); so.setAccessible(true); int[] sr0=(int[])so.get(null); int[] synthRows=new int[sr0.length-1]; System.arraycopy(sr0,1,synthRows,0,synthRows.length);
    int[] p=(int[])pf.get(s);
    Vector C=javax.microedition.media.Manager.CLIPS;
    String[] names={"BASIC NOTE v3 85","next preset, CHORD v5 95","next preset, ARP v4 85 MOVE LIGHT","+3 presets, CHORD v5 90 MOVE MORE, keys steer","Q + new root, page switch every 20 s","TAPE CHORD v5 95 RESO 40 SPACE 80"};
    int totErr=0, totHole=0, totClick=0, totClip=0, totTimbre=0, totSilent=0; long t00=System.currentTimeMillis();
    StringBuffer heap=new StringBuffer();
    key(' '); // SEQ page: starts
    for(int ph=0; ph<names.length; ph++){
      // phase setup (SEQ rows set as the B/N keys would)
      switch(ph){
        case 1: key(' '); key('\n'); key(' '); p[Synth.P_PLAY]=1; p[Synth.P_VOICE]=2; p[Synth.P_BPM]=10; break;
        case 2: key(' '); key('\n'); key(' '); p[Synth.P_PLAY]=2; p[Synth.P_VOICE]=1; p[Synth.P_BPM]=0; p[Synth.P_MOVE]=1; break;
        case 3: key(' '); key('\n'); key('\n'); key('\n'); key(' '); p[Synth.P_PLAY]=1; p[Synth.P_VOICE]=2; p[Synth.P_BPM]=5; p[Synth.P_MOVE]=2; break;
        case 4: p[Synth.P_MOVE]=0; break;
        case 5: key(' '); while(!pname().equals("TAPE")) { key('\n'); Thread.sleep(50);} p[Synth.P_RESO]=40; p[Synth.P_SPACE]=80; key(' '); p[Synth.P_PLAY]=1; p[Synth.P_VOICE]=2; p[Synth.P_BPM]=10; break;
      }
      if(!(Boolean)get(sp)) key(' ');
      if(!(Boolean)get(gf)) key('a');
      Thread.sleep(1500);
      int[] timbre=new int[synthRows.length]; for(int i=0;i<timbre.length;i++) timbre[i]=p[synthRows[i]];
      int dtime=p[Synth.P_DTIME];
      int c0=C.size(); long t0=System.currentTimeMillis(); int err=0, timbreBad=0; long lastKey=t0, lastPage=t0; int k=0; String steer="adgjfhskl";
      while(System.currentTimeMillis()-t0<PH){ Thread.sleep(200); long now=System.currentTimeMillis();
        String m=(String)get(mf); if(m!=null && (m.indexOf("ERR")>=0 || m.indexOf("rror")>=0 || m.indexOf("xception")>=0)){ err++; System.out.println("  msg: "+m); }
        for(int i=0;i<timbre.length;i++) if(p[synthRows[i]]!=timbre[i]){ timbreBad++; System.out.println("  timbre changed: row "+Synth.PARAM_NAMES[synthRows[i]]+" "+timbre[i]+" -> "+p[synthRows[i]]); timbre[i]=p[synthRows[i]]; }
        if(p[Synth.P_DTIME]!=dtime){ timbreBad++; dtime=p[Synth.P_DTIME]; }
        if((ph==3 || ph==4) && now-lastKey>7000){ lastKey=now; char c=steer.charAt(k++%steer.length()); if(ph==4 && k%3==0 && (Boolean)get(sp)){ key('q'); Thread.sleep(300); } key(c); }
        if(ph==4 && now-lastPage>20000){ lastPage=now; key(' '); }
        if(!(Boolean)get(gf)){ System.out.println("  sequence stopped by itself!"); err++; if(!(Boolean)get(sp)) key(' '); if(!(Boolean)get(gf)) key('a'); }
      }
      if(ph==4 && !(Boolean)get(sp)) key(' ');
      // clip analysis for the phase
      int n=C.size()-c0, hole=0, click=0, clip=0, silent=0; long minD=1<<30, maxD=0, sumD=0, worstHole=0;
      for(int i=c0;i<C.size();i++){ long[] c=(long[])C.elementAt(i); if(c[2]==0) continue; long d=c[1]*1000/2/c[2]; minD=Math.min(minD,d); maxD=Math.max(maxD,d); sumD+=d;
        if(c[3]>300||c[4]>300) click++; if(c[5]>32000) clip++; if(c[5]<500) silent++;
        if(i+1<C.size()){ long[] nx=(long[])C.elementAt(i+1); long gap=nx[0]-c[0]-d; if(gap>150){ hole++; worstHole=Math.max(worstHole,gap);} } }
      Runtime rt=Runtime.getRuntime(); System.gc(); Thread.sleep(200); System.gc(); long used=(rt.totalMemory()-rt.freeMemory())/1024;
      heap.append(used).append(" KB  ");
      System.out.println("phase "+(ph+1)+" ["+names[ph]+"] preset "+pname()+": "+n+" clips, step "+minD+"-"+maxD+" ms (avg "+(n>0?sumD/n:0)+"), holes "+hole+(hole>0?" (worst "+worstHole+" ms)":"")+", edge clicks "+click+", peaks>32000 "+clip+", silent "+silent+", timbre changes "+timbreBad+", errors "+err+", heap after GC "+used+" KB");
      totErr+=err; totHole+=hole; totClick+=click; totClip+=clip; totTimbre+=timbreBad; totSilent+=silent;
    }
    System.out.println("TOTAL "+(System.currentTimeMillis()-t00)/60000.0+" min, "+C.size()+" clips: holes "+totHole+", clicks "+totClick+", peaks "+totClip+", silent "+totSilent+", timbre changes "+totTimbre+", errors "+totErr+"; heap per phase: "+heap);
    System.exit(0);
  }
}
