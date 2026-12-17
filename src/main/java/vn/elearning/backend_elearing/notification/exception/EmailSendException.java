package vn.elearning.backend_elearing.notification.exception;

/** Gửi email thất bại. Ném ra để consumer RabbitMQ thử lại rồi đưa vào DLQ. */
public class EmailSendException extends RuntimeException {

    public EmailSendException(String message, Throwable cause) {
        super(message, cause);
    }
}
