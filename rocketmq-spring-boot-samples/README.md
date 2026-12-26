# rocketmq-spring-boot-samples

[![License](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](https://www.apache.org/licenses/LICENSE-2.0.html)

It's a demo project for how to use [rocketmq-spring-boot](https://github.com/apache/rocketmq-spring)

Run the test case locally
1. build and install the rocketmq-spring-boot-starter

2. startup rocketmq according to quick-start, verify the namesvr and broker startup correctly, Note: DON'T do "Shutdown Servers" step.
http://rocketmq.apache.org/docs/quick-start/

3. create topics for the demo test cases
```
bash bin/mqadmin updateTopic -c DefaultCluster -t string-topic
bash bin/mqadmin updateTopic -c DefaultCluster -t order-paid-topic
bash bin/mqadmin updateTopic -c DefaultCluster -t message-ext-topic
bash bin/mqadmin updateTopic -c DefaultCluster -t spring-transaction-topic
```
4. run tests

```
# open a terminal, run produce
cd rocketmq-produce-demo
mvn clean package
java -jar target/rocketmq-produce-demo-0.0.1-SNAPSHOT.jar

# open another terminal, run consume
cd rocketmq-consume-demo
mvn clean package
java -jar target/rocketmq-consume-demo-0.0.1-SNAPSHOT.jar
```

## Retry a message

Replace `onMessage` in [MessageExtConsumer](rocketmq-consume-demo/src/main/java/org/apache/rocketmq/samples/springboot/consumer/MessageExtConsumer.java)
to fail the first delivery of each message:

```java
@Override
public void onMessage(MessageExt message) {
    if (message.getReconsumeTimes() == 0) {
        throw new IllegalStateException("Fail the first delivery");
    }
    System.out.printf("Received %s, reconsumeTimes=%d%n",
        new String(message.getBody(), java.nio.charset.StandardCharsets.UTF_8),
        message.getReconsumeTimes());
}
```

Rebuild and start the consumer **before** running the producer.
`MessageExtConsumer.prepareStart` sets the consume timestamp to the current time.
Look for the failure on the first delivery and `Received I'm from tag0, reconsumeTimes=1` on redelivery.

`RocketMQListener.onMessage` returns `void`. In the default concurrent mode,
the [listener container](../rocketmq-spring-boot/src/main/java/org/apache/rocketmq/spring/support/DefaultRocketMQListenerContainer.java)
returns `RECONSUME_LATER` when an exception escapes the listener.
If you catch the exception and return normally, the container treats the message as consumed.
In orderly mode, the same exception suspends the current queue for `suspendCurrentQueueTimeMillis`.
