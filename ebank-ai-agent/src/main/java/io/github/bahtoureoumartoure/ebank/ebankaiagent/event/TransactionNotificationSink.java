package io.github.bahtoureoumartoure.ebank.ebankaiagent.event;

@FunctionalInterface
public interface TransactionNotificationSink {

  boolean notifyUser(TransactionCreatedEvent event, String formattedMessage);
}
