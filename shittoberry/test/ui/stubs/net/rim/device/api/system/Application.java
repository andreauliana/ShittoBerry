package net.rim.device.api.system;
public class Application { static Application A=new Application(); public static Application getApplication(){return A;} public synchronized void invokeLater(Runnable r){ r.run(); } public Object getAppEventLock(){return this;} public void invokeAndWait(Runnable r){r.run();} }
