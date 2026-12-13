// SPDX-License-Identifier: GPL-2.0-only
// Copyright (C) 2026 Cara Core Informática - Christian Vladimir Uhdre Mulato

package br.com.caracore.eco;

import android.os.Bundle;

import br.com.caracore.eco.aparelho.EcoCoveragePlugin;

import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {

    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(EcoCoveragePlugin.class);
        super.onCreate(savedInstanceState);
    }
}
