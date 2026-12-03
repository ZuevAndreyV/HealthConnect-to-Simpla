package com.example.healthconnectexporter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Экран, который Health Connect открывает по ссылке
 * «Зачем приложению нужны эти данные» / «Политика конфиденциальности».
 *
 * Android 13-: androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE
 * Android 14+: android.intent.action.VIEW_PERMISSION_USAGE через activity-alias
 */
class PermissionsRationaleActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                Scaffold(
                    topBar = { TopAppBar(title = { Text("Доступ к данным здоровья") }) }
                ) { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(16.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "HC to Simpla — экспорт тренировок",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "Приложение читает ваши тренировки из Health Connect и " +
                                "формирует файл маршрута (GPX или JSON), чтобы передать его " +
                                "в приложение Simpla."
                        )

                        Text("Что именно читается", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "• Тренировки (тип, время начала и конца, название)\n" +
                                "• GPS-маршрут тренировки\n" +
                                "• Пульс, скорость, мощность, каденс\n" +
                                "• Дистанция, набор высоты, шаги\n" +
                                "• Активные и общие калории"
                        )

                        Text("Как используются данные", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Данные используются только для формирования файла выгрузки по " +
                                "вашему нажатию. Приложение работает полностью на устройстве: " +
                                "ничего не отправляется на наши серверы, не используется для " +
                                "рекламы и не передаётся третьим лицам, кроме приложения-получателя, " +
                                "которое вы выберете сами."
                        )

                        Text("Только чтение", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Приложение не запрашивает право записи: оно не может изменить " +
                                "или удалить ваши данные в Health Connect. Доступ можно отозвать " +
                                "в любой момент в настройках Health Connect."
                        )

                        Button(
                            onClick = { finish() },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Понятно") }
                    }
                }
            }
        }
    }
}
