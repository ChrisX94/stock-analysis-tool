package idv.xchris.twstock.util;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.bots.DefaultAbsSender;
import org.telegram.telegrambots.bots.DefaultBotOptions;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import java.util.ArrayList;
import java.util.List;
@Component
public class TelegramNotifyApp extends DefaultAbsSender {
    // 1. 填入你的資料
    private final String BOT_TOKEN;

    // 直接在建構子參數上使用 @Value
    @Autowired
    public TelegramNotifyApp(
            @Value("${telegram.bot.token}") String botToken){
        super(new DefaultBotOptions());
        this.BOT_TOKEN = botToken;
    }

    @Override
    public String getBotToken() {return BOT_TOKEN;}

    // 發送通知的核心方法
    public void sendMessage(String chatId, String text) {
        SendMessage sm = SendMessage.builder()
                .chatId(chatId)
                .text(text)
                .parseMode("HTML")
                .build();
        try {
            execute(sm);
        } catch (TelegramApiException e) {
            System.err.println("發送失敗給 " + chatId + ": " + e.getMessage());
        }
    }

}