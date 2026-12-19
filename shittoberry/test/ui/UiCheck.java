import sg.*;
import java.lang.reflect.*;
public class UiCheck {
  static SynthScreen s; static Method kc,pt; static int fails=0;
  static Object get(String f) throws Exception{Field x=SynthScreen.class.getDeclaredField(f);x.setAccessible(true);return x.get(s);}
  static int[] P() throws Exception{return (int[])get("p");}
  static void key(char c) throws Exception{ kc.invoke(s,c,0,0); paint(); }
  static void paint() throws Exception{ java.awt.image.BufferedImage bi=new java.awt.image.BufferedImage(320,240,1); pt.invoke(s,new net.rim.device.api.ui.Graphics(bi.createGraphics())); }
  static int starts(){ return javax.microedition.media.Manager.LOG.size(); }
  static void waitStarts(int n,int ms) throws Exception{ long t=System.currentTimeMillis()+ms; while(starts()<n && System.currentTimeMillis()<t) Thread.sleep(50); }
  static void check(String what, boolean ok, String info){ System.out.println((ok?"OK   ":"FAIL ")+what+(info.length()>0?"  ["+info+"]":"")); if(!ok) fails++; }
  static String presetNameNow() throws Exception { Method m=SynthScreen.class.getDeclaredMethod("presetName",int.class); m.setAccessible(true); return (String)m.invoke(s,(Integer)get("preset")); }
  public static void main(String[] a) throws Exception {
    s=new SynthScreen(); kc=SynthScreen.class.getDeclaredMethod("keyChar",char.class,int.class,int.class); kc.setAccessible(true);
    pt=SynthScreen.class.getDeclaredMethod("paint",net.rim.device.api.ui.Graphics.class); pt.setAccessible(true); paint();
    check("start-up sound BASIC, PLAY NOTE", Synth.PRESET_NAMES[(Integer)get("preset")].equals("BASIC") && P()[Synth.P_PLAY]==Synth.PLAY_NOTE, Synth.PRESET_NAMES[(Integer)get("preset")]);
    int n0=starts(); key('a'); waitStarts(n0+1,5000);
    check("note key A plays a WAV", starts()>n0, ""+javax.microedition.media.Manager.LOG.lastElement());
    key('\n'); check("ENTER = next preset (TAPE), sound only", Synth.PRESET_NAMES[(Integer)get("preset")].equals("TAPE") && P()[Synth.P_PLAY]==Synth.PLAY_NOTE, (String)get("msg"));
    key('v'); key('v'); key('v'); int sel=(Integer)get("sel"); int cut0=P()[Synth.P_CUTOFF]; key('b');
    check("C/V move the list, B/N change the value (CUTOFF)", P()[Synth.P_CUTOFF]==cut0-5, "cutoff "+cut0+"->"+P()[Synth.P_CUTOFF]+" "+get("msg"));
    key('n');
    key('x'); check("X octave up", (Integer)get("octave")==5, ""); key('z');
    n0=starts(); key('r'); waitStarts(n0+1,5000); check("R plays again", starts()>n0, "");
    n0=starts(); key('"'); waitStarts(n0+1,8000); check("ALT+L loop to sample (loop player)", starts()>n0 && ((String)javax.microedition.media.Manager.LOG.lastElement()).endsWith("loop=-1") && (Boolean)get("hold"), ""+javax.microedition.media.Manager.LOG.lastElement());
    key('"'); check("ALT+L again stops the loop", !(Boolean)get("hold"), "");
    // SEQ
    int[] before=(int[])P().clone(); n0=starts(); key(' ');
    check("SPACE starts the four chords", (Boolean)get("genOn"), (String)get("msg"));
    waitStarts(n0+3,25000); int[] after=P();
    boolean same=true; for(int i=0;i<Synth.NPARAMS;i++) if(before[i]!=after[i]) same=false;
    check("SEQ plays steps by itself (3 clips)", starts()>=n0+3, (starts()-n0)+" clips, now: "+get("seqNow"));
    check("SEQ never changes the sound parameters", same, "");
    int root=(Integer)get("lastNote"); n0=starts(); key('d'); 
    check("a key in SEQ: new root, four new chords", (Integer)get("lastNote")!=root && ((String)get("msg")).indexOf("new chords")>=0, (String)get("msg"));
    waitStarts(n0+1,15000); check("the new chords play", starts()>n0, ""+get("seqNow"));
    String c1=(String)get("msg"); n0=starts(); key(' '); waitStarts(n0+1,15000); String c2=(String)get("msg");
    check("SPACE while playing: four new chords, still playing", (Boolean)get("genOn") && !c1.substring(c1.indexOf(" ")).equals(c2.substring(c2.indexOf(" "))), c1+" -> "+c2);
    int sp0=P()[Synth.P_SPACE]; Method wc=SynthScreen.class.getDeclaredMethod("wheelClick",int.class); wc.setAccessible(true); int g0=starts(); wc.invoke(s,12345);
    check("wheel click changes SPACE, SEQ not restarted", P()[Synth.P_SPACE]!=sp0 && (Boolean)get("genOn"), "SPACE "+sp0+"->"+P()[Synth.P_SPACE]);
    key('q'); check("Q stops", !(Boolean)get("genOn"), (String)get("msg"));
    key(' '); key('q'); check("SPACE again restarts, Q stops it", !(Boolean)get("genOn"), "");
    n0=starts(); key('g'); key(' '); waitStarts(n0+2,10000); check("stopped: a key then SPACE starts on that root", (Boolean)get("genOn") && (Integer)get("lastNote")%12==7, "root "+Synth.noteName((Integer)get("lastNote")));
    key('q');
    // INT save / load
    key('n'); key('n'); int[] saved=(int[])P().clone(); key('W'); check("CAP+W saves INT 1", ((String)get("msg")).startsWith("SAVED INT 1"), (String)get("msg"));
    key('i'); key('1'); boolean eq=true; for(int i=0;i<Synth.NPARAMS;i++) if(saved[i]!=P()[i]) eq=false;
    check("ALT+1 loads INT 1 (all settings back)", eq, presetNameNow());
    key('q');
    key('/'); check("ALT+G generates (SEQ on)", (Boolean)get("genOn"), (String)get("msg"));
    n0=starts(); waitStarts(n0+2,20000); String p1=(String)get("msg"); key('/'); waitStarts(starts()+1,20000);
    String p2=(String)get("msg"); check("ALT+G again: four new chords", !p1.substring(p1.indexOf(" ")).equals(p2.substring(p2.indexOf(" "))), p1+" -> "+p2);
    key('q'); check("Q stops", !(Boolean)get("genOn"), "");
    key((char)8); check("DEL changes output and stops", !(Boolean)get("genOn"), (String)get("msg")); key((char)8); key((char)8);
    key('+'); check("ALT+O volume up", ((String)get("msg")).startsWith("VOLUME"), (String)get("msg"));
    key('i'); check("I = INIT (BASIC, NOTE, 85 BPM)", P()[Synth.P_PLAY]==Synth.PLAY_NOTE && P()[Synth.P_BPM]==0, "");
    System.out.println("running check: "+fails+" failures"); System.exit(fails);
  }
}
