package net.rim.device.api.ui;
public class Font { public static final int PLAIN=0,BOLD=1; public java.awt.Font awt; static java.awt.image.BufferedImage bi=new java.awt.image.BufferedImage(1,1,1);
 Font(java.awt.Font a){awt=a;} public static Font getDefault(){return new Font(new java.awt.Font("SansSerif",0,12));} public Font derive(int s,int h){float k=Float.parseFloat(System.getProperty("fontScale","1"));return new Font(awt.deriveFont(s==BOLD?java.awt.Font.BOLD:java.awt.Font.PLAIN,h*k));}
 public int getAdvance(String s){return bi.getGraphics().getFontMetrics(awt).stringWidth(s);} public int getHeight(){return bi.getGraphics().getFontMetrics(awt).getHeight();} }
