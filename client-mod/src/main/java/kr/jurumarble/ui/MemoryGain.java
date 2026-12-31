package kr.jurumarble.ui;

/** Apply on the decoder thread once. Keep the user volume control downstream. */
final class MemoryGain {
    private MemoryGain() {}
    static int sample(int pcm){
        double magnitude=Math.abs(pcm)*2.25;
        // Soft knee only for peaks above 90% full scale.
        if(magnitude>29490) magnitude=29490+3277*Math.tanh((magnitude-29490)/3277);
        return (int)Math.round(Math.copySign(magnitude,pcm));
    }
    static void apply(byte[] pcm){
        for(int i=0;i<pcm.length;i+=2){
            int value=sample((pcm[i]&255)|(pcm[i+1]<<8));
            pcm[i]=(byte)value;
            pcm[i+1]=(byte)(value>>8);
        }
    }
}
