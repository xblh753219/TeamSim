package campustrade;

class TeamSimException extends Exception {
    TeamSimException(String message) { super(message); }
}

class VoiceException extends TeamSimException {
    VoiceException(String message) { super(message); }
}
