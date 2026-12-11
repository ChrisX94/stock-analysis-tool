package idv.xchris.twstock.ai.client;

/** LLM 呼叫失敗（連不到、逾時、4xx/5xx、未設定） 自訂例外的目的：Service 可以只針對「LLM 失敗」做 fallback，不會把資料庫錯誤之類的也吞掉； GlobalExceptionHandler 也能針對它回 503*/
public class LlmServiceException extends RuntimeException{
    public LlmServiceException(String message) {super(message);}
    public LlmServiceException(String message, Throwable cause) {super(message, cause);}

}
