package campustrade;

interface LlmClient {
    String respond(Meeting meeting, Role speaker, String input) throws TeamSimException;
}