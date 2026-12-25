package ir.mali.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Composable
fun FinanceScreen() {
    val c = LocalContext.current
    val appearance = remember { c.getSharedPreferences("appearance", 0) }
    var themeMode by remember { mutableStateOf(appearance.getString("theme", "system") ?: "system") }
    val dark = themeMode == "dark" || (themeMode == "system" && isSystemInDarkTheme())
    val records by Store.items.collectAsState()
    var month by remember { mutableStateOf(Jalali.from(today()).copy(d = 1)) }
    var form by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Item?>(null) }
    var removing by remember { mutableStateOf<Item?>(null) }
    var error by remember { mutableStateOf("") }
    var loanDetail by remember { mutableStateOf<Long?>(null) }
    var tab by remember { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var calendar by remember { mutableStateOf(false) }
    var selectedDay by remember { mutableStateOf<Int?>(null) }
    val export = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching { requireNotNull(c.contentResolver.openOutputStream(uri)).use { it.write(Store.encode(records).toByteArray()) } }.onFailure { error = "خطا در پشتیبان‌گیری" }
    }
    var restoreText by remember { mutableStateOf<String?>(null) }
    val restore = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            val bytes = requireNotNull(c.contentResolver.openInputStream(uri)).use { it.readNBytes(8 * 1024 * 1024 + 1) }
            require(bytes.size <= 8 * 1024 * 1024)
            val text = bytes.decodeToString()
            Store.decode(text)
            restoreText = text
        }.onFailure { error = "فایل پشتیبان نامعتبر است" }
    }
    var reminderItem by remember { mutableStateOf<Item?>(null) }
    var settings by remember { mutableStateOf(false) }
    val balance = Installments.balance(records, month)
    fun move(delta: Int) {
        val n = month.monthIndex + delta
        if (n / 12 in 1300..1470) { month = J(n / 12, n % 12 + 1, 1); selectedDay = null }
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = if (dark) darkColorScheme(primary = Color(0xFF80D9BD), onPrimary = Color(0xFF00382D), background = Color(0xFF101A18), surface = Color(0xFF192723), surfaceVariant = Color(0xFF253832), onSurface = Color(0xFFE2EFE9), onSurfaceVariant = Color(0xFFB8CDC3), primaryContainer = Color(0xFF006B58), onPrimaryContainer = Color.White) else lightColorScheme(primary = Color(0xFF006B58), surface = Color.White, background = Color(0xFFF3F6F5), surfaceVariant = Color(0xFFEAF0ED), primaryContainer = Color(0xFF006B58), onPrimaryContainer = Color.White), typography = maliTypography()) {
            Scaffold(bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    listOf("امروز","وام‌ها","تقویم","آینده","تنظیمات").forEachIndexed { index, label ->
                        NavigationBarItem(selected = tab == index, onClick = { tab = index; selectedDay = null; calendar = index == 2 }, icon = { MaliIcon(listOf("calendar","bank","calendar","chart","settings")[index]) }, label = { Text(label, style = MaterialTheme.typography.labelSmall) })
                    }
                }
            }, floatingActionButton = { ExtendedFloatingActionButton(onClick = { editing = null; form = true }, icon = { MaliIcon("plus", Color.White) }, text = { Text("قسط جدید") }, containerColor = Color(0xFF006B58), contentColor = Color.White) }) { padding ->
                LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 90.dp, top = 4.dp)) {
                    item {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("مالی", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { reminderItem = null; settings = true }) { MaliIcon("bell") }
                            Box {
                                IconButton(onClick = { menu = true }) { MaliIcon("more") }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(text = { Text("پشتیبان‌گیری") }, onClick = { menu = false; export.launch("mali-backup.json") })
                                    DropdownMenuItem(text = { Text("بازیابی") }, onClick = { menu = false; restore.launch(arrayOf("application/json", "text/plain")) })
                                }
                            }
                        }
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            IconButton(onClick = { move(-1) }) { MaliIcon("right") }
                            TextButton(onClick = { calendar = !calendar }) { MaliIcon("calendar"); Spacer(Modifier.width(6.dp)); Text(listOf("فروردین","اردیبهشت","خرداد","تیر","مرداد","شهریور","مهر","آبان","آذر","دی","بهمن","اسفند")[month.m-1] + " " + fa(month.y.toString())) }
                            IconButton(onClick = { move(1) }) { MaliIcon("left") }
                        }
                    }
                    if (tab == 0) item {
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(listOf(Color(0xFF004D40), Color(0xFF00866D)))).padding(14.dp).animateContentSize()) {
                            Text("مانده اقساط ماه", color = Color(0xFFBDEBDD), style = MaterialTheme.typography.labelMedium)
                            AnimatedContent(targetState = balance.remaining, label = "balance") { amount ->
                                Text(money(amount), color = Color.White, style = MaterialTheme.typography.headlineSmall)
                            }
                            Text(rial(balance.remaining), color = Color(0xFFBDEBDD), style = MaterialTheme.typography.labelSmall)
                            val progress by animateFloatAsState(if (balance.total == 0L) 0f else balance.paid.toFloat() / balance.total, label = "payment")
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(4.dp), color = Color(0xFF9AF0C9), trackColor = Color(0xFF398D7D))
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth()) {
                                Column(Modifier.weight(1f)) {
                                    Text("کل اقساط", color = Color(0xFFBDEBDD), style = MaterialTheme.typography.labelSmall)
                                    Text(money(balance.total), color = Color.White, style = MaterialTheme.typography.labelMedium)
                                    Text(rial(balance.total), color = Color(0xFFBDEBDD), style = MaterialTheme.typography.labelSmall)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text("پرداخت شده", color = Color(0xFFBDEBDD), style = MaterialTheme.typography.labelSmall)
                                    Text(money(balance.paid), color = Color.White, style = MaterialTheme.typography.labelMedium)
                                    Text(rial(balance.paid), color = Color(0xFFBDEBDD), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    if (tab == 3) item { MonthlyCharts(Installments.monthly(records, month), month) }
                    if (tab == 1) items(records.groupBy { it.series }.values.toList(), key = { "series_" + it.first().series }) { group ->
                        LoanSummary(group, onClick = { loanDetail = group.first().series })
                    }
                    if (tab == 3) items((0..11).map { offset -> val n = month.monthIndex + offset; J(n / 12, n % 12 + 1, 1) }.filter { it.y <= 1470 }) { future ->
                        val b = Installments.balance(records, future)
                        Card { Column(Modifier.fillMaxWidth().padding(12.dp)) { Text(dateText(future)); Text(money(b.remaining)); Text(rial(b.remaining), style = MaterialTheme.typography.labelSmall) } }
                    }
                    if (tab == 4) item {
                        Column {
                            Text("تنظیمات مالی", style = MaterialTheme.typography.titleLarge)
                            SecuritySetting()
                            TextButton(onClick = { (c as? MainActivity)?.showReminderSetup() }) { Text("مجوزها و صدای یادآوری") }
                            TextButton(onClick = { (c as? MainActivity)?.testAlarm() }) { Text("آزمایش آلارم پس از ۱۵ ثانیه") }
                            TextButton(onClick = { (c as? MainActivity)?.batterySettings() }) { Text("بهینه‌سازی باتری") }
                            Text("ظاهر برنامه", style = MaterialTheme.typography.titleMedium)
                            listOf("system" to "مطابق گوشی", "light" to "روشن", "dark" to "تیره").forEach { (value, label) ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = themeMode == value, onClick = { themeMode = value; appearance.edit().putString("theme", value).apply() })
                                    Text(label)
                                }
                            }
                            TextButton(onClick = { reminderItem = null; settings = true }) { Text("تنظیم یادآوری") }
                            TextButton(onClick = { export.launch("mali-backup.json") }) { Text("پشتیبان‌گیری") }
                            TextButton(onClick = { restore.launch(arrayOf("application/json", "text/plain")) }) { Text("بازیابی اطلاعات") }
                        }
                    }
                    if (calendar && (tab == 0 || tab == 2)) item {
                        val first = (Jalali.toDate(month).dayOfWeek.value + 1) % 7
                        val days = Jalali.length(month.y, month.m)
                        val monthRecords = Installments.monthly(records, month)
                        val dueDays = monthRecords.filter { it.paidAt == null }.map { it.date.d }.toSet()
                        val current = Jalali.from(today())
                        val selectedRecords = monthRecords.filter { selectedDay == null || it.date.d == selectedDay }
                        val remaining = selectedRecords.filter { it.paidAt == null }.sumOf { it.amount }
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(10.dp)) {
                            Text(if (selectedDay == null) "مانده سررسیدهای ماه" else "مانده سررسید روز " + fa(selectedDay.toString()), style = MaterialTheme.typography.labelMedium)
                            Text(money(remaining), style = MaterialTheme.typography.titleMedium)
                            Text(rial(remaining), style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth()) { listOf("ش","ی","د","س","چ","پ","ج").forEach { Text(it, Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center) } }
                            repeat((first + days + 6) / 7) { week ->
                                Row(Modifier.fillMaxWidth()) {
                                    repeat(7) { col ->
                                        val day = week * 7 + col - first + 1
                                        if (day in 1..days) {
                                            Surface(onClick = { selectedDay = day; editing = null; form = true }, modifier = Modifier.weight(1f).padding(2.dp), color = if (selectedDay == day) MaterialTheme.colorScheme.primaryContainer else if (current.monthIndex == month.monthIndex && current.d == day) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.small) {
                                                Column(Modifier.height(46.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                                    Text(fa(day.toString()), color = if (selectedDay == day) MaterialTheme.colorScheme.onPrimaryContainer else if (day in dueDays) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelMedium)
                                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        monthRecords.filter { it.date.d == day }.distinctBy { it.bank }.take(4).forEach { record ->
                                                            Box(Modifier.size(5.dp).clip(RoundedCornerShape(50)).background(bankTint(record.bank)))
                                                        }
                                                    }
                                                }
                                            }
                                        } else Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                            Row {
                                TextButton(onClick = { selectedDay = null }) { Text("همه ماه") }
                                TextButton(onClick = { month = current.copy(d = 1); selectedDay = current.d }) { Text("امروز") }
                            }
                            monthRecords.distinctBy { it.bank }.forEach { record ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(bankTint(record.bank)))
                                    Spacer(Modifier.width(6.dp))
                                    Text(record.bank.ifBlank { "بدون بانک" }, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    if (tab == 0 || tab == 2) item { Text("اقساط ماه", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 4.dp)) }
                    if ((tab == 0 || tab == 2) && Installments.monthly(records, month).isEmpty()) item { Text("قسطی برای این ماه ثبت نشده است.") }
                    if (tab == 0 || tab == 2) items(Installments.monthly(records, month).filter { selectedDay == null || it.date.d == selectedDay }, key = { it.id }) { record ->
                        val paid = record.paidAt != null
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp)) {
                            Column(Modifier.fillMaxWidth().padding(10.dp).animateContentSize()) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) { BankMark(record.bank); Spacer(Modifier.width(8.dp)); Text(record.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                    Text(if (paid) "پرداخت شد" else "پرداخت نشده", color = if (paid) Color(0xFF08783E) else Color(0xFFB3261E))
                                }
                                Text(record.bank + "  •  " + dateText(record.date), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(money(record.amount), style = MaterialTheme.typography.titleMedium)
                                Text(rial(record.amount), style = MaterialTheme.typography.bodySmall)
                                Row {
                                    TextButton(onClick = { runCatching { Installments.setPaid(c, record.id, !paid) }.onFailure { error = "خطا در ذخیره" } }) { Text(if (paid) "لغو پرداخت" else "ثبت پرداخت") }
                                    IconButton(onClick = { editing = record; form = true }) { MaliIcon("edit") }
                                    IconButton(onClick = { removing = record }) { MaliIcon("trash", Color(0xFFB3261E)) }
                                    IconButton(onClick = { reminderItem = record; settings = true }) { MaliIcon("bell") }
                                }
                            }
                        }
                    }
                }
            }
            loanDetail?.let { series ->
                val group = records.filter { it.series == series }.sortedBy { it.due }
                if (group.isNotEmpty()) AlertDialog(onDismissRequest = { loanDetail = null }, title = { Text("جزئیات وام") }, text = {
                    Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LoanSummary(group, onClick = {})
                        Text("جمع اقساط: " + money(group.sumOf { it.amount }))
                        Text(rial(group.sumOf { it.amount }), style = MaterialTheme.typography.labelSmall)
                        group.forEach { record ->
                            HorizontalDivider()
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(dateText(record.date))
                                    Text(money(record.amount))
                                    Text(rial(record.amount), style = MaterialTheme.typography.labelSmall)
                                }
                                Checkbox(checked = record.paidAt != null, onCheckedChange = { value -> runCatching { Installments.setPaid(c, record.id, value) }.onFailure { error = "خطا در ذخیره" } })
                                IconButton(onClick = { loanDetail = null; editing = record; form = true }) { MaliIcon("edit") }
                                IconButton(onClick = { loanDetail = null; removing = record }) { MaliIcon("trash") }
                            }
                        }
                    }
                }, confirmButton = { TextButton(onClick = { loanDetail = null }) { Text("بستن") } })
            }
            if (form) {
                val target = editing
                var title by remember { mutableStateOf(target?.title ?: "") }
                var bank by remember { mutableStateOf(target?.bank ?: "") }
                var amount by remember { mutableStateOf(target?.amount?.toString() ?: "") }
                var date by remember { mutableStateOf(dateText(target?.date ?: selectedDay?.let { month.copy(d = it) } ?: Jalali.from(today()))) }
                var count by remember { mutableStateOf("1") }
                var interval by remember { mutableStateOf("1") }
                var repeatMode by remember { mutableIntStateOf(1) }
                var previouslyPaid by remember { mutableStateOf("0") }
                var future by remember { mutableStateOf(false) }
                var invalid by remember { mutableStateOf(false) }
                AlertDialog(onDismissRequest = { form = false }, title = { Text(if (target == null) "ثبت قسط" else "ویرایش قسط") }, text = {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(title, { title = it }, label = { Text("عنوان") }, singleLine = true)
                        OutlinedTextField(amount, { amount = it }, label = { Text("مبلغ قسط (تومان)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                        number(amount)?.takeIf { it in 1..1_000_000_000_000L }?.let { Text(rial(it)) }
                        if (target == null) {
                            OutlinedTextField(bank, { bank = it }, label = { Text("بانک") }, singleLine = true)
                            var bankMenu by remember { mutableStateOf(false) }
                            Box {
                                TextButton(onClick = { bankMenu = true }) { Text("انتخاب بانک") }
                                DropdownMenu(expanded = bankMenu, onDismissRequest = { bankMenu = false }) {
                                    listOf("ملی","ملت","تجارت","صادرات","سپه","مسکن","کشاورزی","رفاه","رسالت","مهر ایران","پاسارگاد","سامان","پارسیان","اقتصاد نوین","شهر","آینده","دی","سینا","کارآفرین","پست بانک").forEach { name ->
                                        DropdownMenuItem(text = { Text("بانک " + name) }, onClick = { bank = "بانک " + name; bankMenu = false })
                                    }
                                }
                            }
                            OutlinedTextField(date, { date = it }, label = { Text("تاریخ شمسی سال/ماه/روز") }, singleLine = true)
                            Text("تکرار سررسید", style = MaterialTheme.typography.titleMedium)
                            listOf("فقط یک بار", "هر ماه — تعداد مشخص", "هر ماه — نامحدود").forEachIndexed { index, label ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = repeatMode == index, onClick = { repeatMode = index })
                                    Text(label)
                                }
                            }
                            if (repeatMode == 1) OutlinedTextField(count, { count = it }, label = { Text("تعداد اقساط") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                            if (repeatMode != 0) Text("در ماه کوتاه‌تر، آخرین روز ماه", style = MaterialTheme.typography.labelSmall)
                        } else Row { Checkbox(future, { future = it }); Text("اقساط آینده نیز تغییر کنند") }
                        if (invalid) Text("اطلاعات را بررسی کنید", color = MaterialTheme.colorScheme.error)
                    }
                }, confirmButton = { TextButton(onClick = {
                    runCatching {
                        val value = requireNotNull(number(amount))
                        if (target == null) {
                            val p = date.split("/").map { requireNotNull(number(it)).toInt() }
                            require(p.size == 3)
                            Installments.add(c, title, bank, value, J(p[0], p[1], p[2]), if (repeatMode == 1) requireNotNull(number(count)).toInt() else 1, 0, 1, repeatMode == 2)
                        } else Installments.change(c, target.id, title, value, future)
                    }.onSuccess { Reminders.schedule(c); form = false }.onFailure { invalid = true }
                }) { Text("ذخیره") } }, dismissButton = { TextButton(onClick = { form = false }) { Text("انصراف") } })
            }
            removing?.let { record ->
                AlertDialog(onDismissRequest = { removing = null }, title = { Text("حذف قسط؟") }, text = { Text(record.title) },
                    confirmButton = { TextButton(onClick = { runCatching { Installments.remove(c, record.id) }.onFailure { error = "خطا در حذف" }; removing = null }) { Text("حذف همین قسط") } },
                    dismissButton = { TextButton(onClick = { removing = null }) { Text("انصراف") } })
            }
            if (settings) {
                val prefs = c.getSharedPreferences("reminders", 0)
                var hour by remember { mutableStateOf(prefs.getInt("hour_${reminderItem?.id}", prefs.getInt("hour", 9)).toString()) }
                var minute by remember { mutableStateOf(prefs.getInt("minute_${reminderItem?.id}", prefs.getInt("minute", 0)).toString()) }
                AlertDialog(onDismissRequest = { settings = false }, title = { Text("ساعت یادآوری") }, text = { Column {
                    if (!c.getSystemService(android.app.AlarmManager::class.java).canScheduleExactAlarms()) {
                        Text("برای یادآوری دقیق، مجوز آلارم را فعال کنید.")
                        TextButton(onClick = { runCatching { c.startActivity(android.content.Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:" + c.packageName))) }.onFailure { error = "تنظیمات مجوز در دسترس نیست" } }) { Text("فعال‌سازی آلارم دقیق") }
                    }
                    OutlinedTextField(hour, { hour = it }, label = { Text("ساعت") })
                    OutlinedTextField(minute, { minute = it }, label = { Text("دقیقه") })
                } }, confirmButton = { TextButton(onClick = {
                    runCatching { val h = requireNotNull(number(hour)).toInt(); val m = requireNotNull(number(minute)).toInt(); val target = reminderItem; if (target == null) Reminders.setTime(c, h, m) else Reminders.setItemTime(c, target.id, h, m) }.onSuccess { settings = false }.onFailure { error = "ساعت نامعتبر" }
                }) { Text("ذخیره") } }, dismissButton = { TextButton(onClick = { settings = false }) { Text("انصراف") } })
            }
            restoreText?.let { backup ->
                AlertDialog(onDismissRequest = { restoreText = null }, title = { Text("جایگزینی اطلاعات؟") }, text = { Text("اطلاعات فعلی با محتوای فایل پشتیبان جایگزین می‌شود.") }, confirmButton = { TextButton(onClick = { runCatching { Store.update(c) { Store.decode(backup) } }.onFailure { error = "خطا در بازیابی" }; restoreText = null }) { Text("بازیابی") } }, dismissButton = { TextButton(onClick = { restoreText = null }) { Text("انصراف") } })
            }
            if (error.isNotEmpty()) AlertDialog(onDismissRequest = { error = "" }, title = { Text(error) }, confirmButton = { TextButton(onClick = { error = "" }) { Text("باشه") } })
        }
    }
}

@Composable
private fun MaliIcon(name: String, tint: Color = MaterialTheme.colorScheme.primary) {
    Canvas(Modifier.size(22.dp)) {
        fun line(x: Float, y: Float, a: Float, b: Float) = drawLine(tint, Offset(size.width*x, size.height*y), Offset(size.width*a, size.height*b), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        when(name) {
            "chart" -> { line(.2f,.8f,.2f,.5f); line(.5f,.8f,.5f,.2f); line(.8f,.8f,.8f,.4f) }
            "settings" -> { drawCircle(tint, size.minDimension*.3f, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx())); drawCircle(tint, size.minDimension*.1f); line(.5f,.02f,.5f,.2f); line(.5f,.8f,.5f,.98f); line(.02f,.5f,.2f,.5f); line(.8f,.5f,.98f,.5f) }
            "plus" -> { line(.2f,.5f,.8f,.5f); line(.5f,.2f,.5f,.8f) }
            "left" -> { line(.65f,.2f,.35f,.5f); line(.35f,.5f,.65f,.8f) }
            "right" -> { line(.35f,.2f,.65f,.5f); line(.65f,.5f,.35f,.8f) }
            "more" -> { for (y in listOf(.2f,.5f,.8f)) drawCircle(tint, 1.8.dp.toPx(), Offset(size.width*.5f,size.height*y)) }
            "bell" -> { line(.2f,.7f,.8f,.7f); line(.3f,.7f,.3f,.35f); line(.3f,.35f,.5f,.15f); line(.5f,.15f,.7f,.35f); line(.7f,.35f,.7f,.7f); line(.43f,.85f,.57f,.85f) }
            "trash" -> { line(.2f,.25f,.8f,.25f); line(.4f,.12f,.6f,.12f); line(.3f,.35f,.35f,.85f); line(.35f,.85f,.65f,.85f); line(.65f,.85f,.7f,.35f) }
            "edit" -> { line(.2f,.8f,.7f,.3f); line(.3f,.9f,.8f,.4f); line(.7f,.3f,.8f,.4f); line(.2f,.8f,.2f,.9f); line(.2f,.9f,.3f,.9f) }
            "calendar" -> { line(.15f,.25f,.85f,.25f); line(.15f,.25f,.15f,.85f); line(.85f,.25f,.85f,.85f); line(.15f,.85f,.85f,.85f); line(.15f,.45f,.85f,.45f); line(.35f,.1f,.35f,.3f); line(.65f,.1f,.65f,.3f) }
            else -> { line(.1f,.35f,.5f,.1f); line(.5f,.1f,.9f,.35f); line(.1f,.4f,.9f,.4f); line(.1f,.85f,.9f,.85f); for (x in listOf(.25f,.5f,.75f)) line(x,.5f,x,.75f) }
        }
    }
}

@Composable
private fun LoanSummary(group: List<Item>, onClick: () -> Unit) {
    val first = group.first()
    val total = group.sumOf { it.amount }
    val paid = group.filter { it.paidAt != null }.sumOf { it.amount }
    val tint = bankTint(first.bank)
    Card(onClick = onClick, colors = CardDefaults.cardColors(containerColor = tint.copy(alpha = .09f))) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { BankMark(first.bank); Spacer(Modifier.width(8.dp)); Text(first.bank, color = tint, style = MaterialTheme.typography.titleMedium) }
            Text(first.title)
            Text("مانده: " + money(total - paid), style = MaterialTheme.typography.titleMedium)
            Text(rial(total - paid), style = MaterialTheme.typography.labelSmall)
            LinearProgressIndicator(progress = { if (total == 0L) 0f else paid.toFloat()/total }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), color = tint)
            Text("پایان: " + dateText(group.maxBy { it.due }.date), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun MonthlyCharts(records: List<Item>, month: J) {
    val total = records.sumOf { it.amount }
    val paid = records.filter { it.paidAt != null }.sumOf { it.amount }
    val fraction by animateFloatAsState(if (total == 0L) 0f else paid.toFloat() / total, label = "donut")
    val green = Color(0xFF009B70)
    val red = Color(0xFFD94A50)
    val days = Jalali.length(month.y, month.m)
    val daily = (1..days).map { day -> records.filter { it.date.d == day } }
    val maximum = daily.maxOfOrNull { list -> list.sumOf { it.amount } }?.coerceAtLeast(1L) ?: 1L
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("وضعیت پرداخت ماه", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(100.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize().padding(8.dp)) {
                        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(12.dp.toPx(), cap = StrokeCap.Round)
                        drawArc(if (total == 0L) Color(0xFFE5EBE8) else red, -90f, 360f, false, style = stroke)
                        if (fraction > 0f) drawArc(green, -90f, 360f * fraction, false, style = stroke)
                    }
                    Text(fa((fraction * 100).toInt().toString()) + "٪", style = MaterialTheme.typography.titleMedium)
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("● پرداخت شده", color = green, style = MaterialTheme.typography.labelMedium)
                    Text(money(paid), style = MaterialTheme.typography.labelMedium)
                    Text(rial(paid), style = MaterialTheme.typography.labelSmall)
                    Text("● پرداخت نشده", color = red, style = MaterialTheme.typography.labelMedium)
                    Text(money(total - paid), style = MaterialTheme.typography.labelMedium)
                    Text(rial(total - paid), style = MaterialTheme.typography.labelSmall)
                }
            }
            HorizontalDivider()
            Text("سررسیدهای ماه", style = MaterialTheme.typography.titleMedium)
            Canvas(Modifier.fillMaxWidth().height(64.dp)) {
                val step = size.width / days
                daily.forEachIndexed { index, list ->
                    val x = size.width - (index + .5f) * step
                    val p = list.filter { it.paidAt != null }.sumOf { it.amount }.toFloat() / maximum
                    val u = list.filter { it.paidAt == null }.sumOf { it.amount }.toFloat() / maximum
                    if (p > 0f) drawLine(green, Offset(x,size.height), Offset(x,size.height*(1-p)), strokeWidth = step*.6f)
                    if (u > 0f) drawLine(red, Offset(x,size.height*(1-p)), Offset(x,size.height*(1-p-u)), strokeWidth = step*.6f)
                }
                val current = Jalali.from(today())
                if (current.monthIndex == month.monthIndex) {
                    val x = size.width - (current.d - .5f) * step
                    drawLine(Color(0xFF344A42), Offset(x,0f), Offset(x,size.height), strokeWidth = 1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5f,5f)))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(1,5,10,15,20,25,days).distinct().forEach { Text(fa(it.toString()), style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}

private fun bankTint(bank: String): Color {
    val colors = listOf("ملت" to 0xFFB3261E, "رسالت" to 0xFF007A9E, "مهر" to 0xFF548B32, "ملی" to 0xFF936B16, "تجارت" to 0xFF2455A4, "صادرات" to 0xFF214A9A, "سپه" to 0xFFB65A17, "مسکن" to 0xFFC75B22, "کشاورزی" to 0xFF527C29, "رفاه" to 0xFF245A9C, "پاسارگاد" to 0xFF9A761B, "سامان" to 0xFF087D9D, "پارسیان" to 0xFF9B3A35, "اقتصاد نوین" to 0xFF72519C, "شهر" to 0xFFB63B44, "آینده" to 0xFF855D30, "دی" to 0xFF137D9B, "سینا" to 0xFF345D9C, "کارآفرین" to 0xFF23774D, "پست بانک" to 0xFF33814B)
    return Color(colors.firstOrNull { bank.contains(it.first) }?.second ?: 0xFF006B58)
}

@Composable
private fun BankMark(bank: String) {
    val tint = bankTint(bank)
    Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = .12f)), contentAlignment = Alignment.Center) {
        MaliIcon("bank", tint)
    }
}

@Composable
private fun SecuritySetting() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("security", 0) }
    var enabled by remember { mutableStateOf(prefs.getBoolean("lock", false)) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("قفل اثر انگشت یا رمز گوشی", Modifier.weight(1f))
        Switch(checked = enabled, onCheckedChange = { value ->
            val manager = context.getSystemService(android.hardware.biometrics.BiometricManager::class.java)
            val methods = android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG or android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
            if (!value || manager.canAuthenticate(methods) == android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS) {
                enabled = value
                prefs.edit().putBoolean("lock", value).apply()
            } else android.widget.Toast.makeText(context, "ابتدا قفل گوشی را فعال کنید", android.widget.Toast.LENGTH_LONG).show()
        })
    }
}
