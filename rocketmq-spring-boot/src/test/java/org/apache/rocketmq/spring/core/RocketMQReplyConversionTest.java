/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.apache.rocketmq.spring.core;

import java.nio.charset.StandardCharsets;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.client.producer.RequestCallback;
import org.apache.rocketmq.common.message.Message;
import org.apache.rocketmq.common.message.MessageExt;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.messaging.support.MessageBuilder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class RocketMQReplyConversionTest {
    @Test
    public void testPlainAndExtendedReplies() throws Exception {
        DefaultMQProducer producer = mock(DefaultMQProducer.class);
        Message plain = new Message("reply", "response".getBytes(StandardCharsets.UTF_8));
        MessageExt extended = new MessageExt();
        when(producer.request(any(Message.class), anyLong())).thenReturn(plain, plain, extended);

        RocketMQTemplate template = new RocketMQTemplate();
        template.setProducer(producer);
        org.springframework.messaging.Message<String> request = MessageBuilder.withPayload("request").build();
        String result = template.sendAndReceive("topic", request, String.class, 1000L);
        assertEquals("response", result);
        assertSame(plain.getBody(), template.sendAndReceive("topic", request, byte[].class, 1000L));
        assertSame(extended, template.sendAndReceive("topic", request, MessageExt.class, 1000L));
    }

    @Test
    public void testAsyncPlainReply() throws Exception {
        DefaultMQProducer producer = mock(DefaultMQProducer.class);
        RocketMQTemplate template = new RocketMQTemplate();
        template.setProducer(producer);
        final String[] replies = new String[1];
        template.sendAndReceive("topic", MessageBuilder.withPayload("request").build(),
            new RocketMQLocalRequestCallback<String>() {
                @Override
                public void onSuccess(String message) {
                    replies[0] = message;
                }

                @Override
                public void onException(Throwable error) {
                    throw new AssertionError(error);
                }
            }, null, 1000L, 0);

        ArgumentCaptor<RequestCallback> callback = ArgumentCaptor.forClass(RequestCallback.class);
        verify(producer).request(any(Message.class), callback.capture(), anyLong());
        callback.getValue().onSuccess(new Message("reply", "response".getBytes(StandardCharsets.UTF_8)));
        assertEquals("response", replies[0]);
    }
}
