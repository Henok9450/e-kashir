package et.ekashir.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.telephony.SmsMessage;

public class SmsReceiver extends BroadcastReceiver {

    public interface SmsListener {
        void onSmsProcessed(TelebirrSmsProcessor.ProcessResult result);
    }

    private static SmsListener sListener;

    public static void setListener(SmsListener listener) {
        sListener = listener;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !"android.provider.Telephony.SMS_RECEIVED".equals(intent.getAction())) {
            return;
        }

        Bundle bundle = intent.getExtras();
        if (bundle == null) return;

        Object[] pdus = (Object[]) bundle.get("pdus");
        if (pdus == null || pdus.length == 0) return;

        String format = bundle.getString("format");
        StringBuilder fullBody = new StringBuilder();
        String originatingAddress = null;
        long timestampMillis = System.currentTimeMillis();

        for (Object pdu : pdus) {
            SmsMessage message;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                message = SmsMessage.createFromPdu((byte[]) pdu, format);
            } else {
                message = SmsMessage.createFromPdu((byte[]) pdu);
            }

            if (message != null) {
                if (originatingAddress == null) {
                    originatingAddress = message.getOriginatingAddress();
                    timestampMillis = message.getTimestampMillis();
                }
                fullBody.append(message.getMessageBody());
            }
        }

        if (fullBody.length() > 0) {
            DynamicSmsParserEngine.ProcessResult dynResult = DynamicSmsParserEngine.processSms(
                    context.getApplicationContext(),
                    originatingAddress,
                    fullBody.toString(),
                    timestampMillis
            );
            if (sListener != null && dynResult != null) {
                sListener.onSmsProcessed(TelebirrSmsProcessor.mapResult(dynResult));
            }
        }
    }
}
