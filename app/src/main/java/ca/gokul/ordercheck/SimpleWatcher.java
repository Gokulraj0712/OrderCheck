package ca.gokul.ordercheck;

import android.text.Editable;
import android.text.TextWatcher;

/** A TextWatcher that runs one thing after every change. */
final class SimpleWatcher implements TextWatcher {
    private final Runnable r;
    SimpleWatcher(Runnable r) { this.r = r; }
    @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
    @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
    @Override public void afterTextChanged(Editable s) { r.run(); }
}
