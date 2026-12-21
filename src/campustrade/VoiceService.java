package campustrade;

interface VoiceService {
    String listen() throws VoiceException;
    void speak(String words) throws VoiceException;
}
