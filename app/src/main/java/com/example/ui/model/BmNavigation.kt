package com.example.ui.model

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.CreditScore
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.CreditScore
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R

data class BmSubTab(
    val id: String,
    @StringRes val labelRes: Int,
    val enginePageId: String,
    val compareOverride: String? = null
)

enum class BmSection(
    val id: String,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val subTabs: List<BmSubTab>
) {
    STATEMENTS(
        id = "statements",
        labelRes = R.string.nav_statements,
        selectedIcon = Icons.Filled.AccountBalance,
        unselectedIcon = Icons.Outlined.AccountBalance,
        subTabs = listOf(
            BmSubTab("dashboard", R.string.tab_dashboard, "dashboard"),
            BmSubTab("income", R.string.tab_income, "income"),
            BmSubTab("balance", R.string.tab_balance, "balance"),
            BmSubTab("cashflow", R.string.tab_cashflow, "cashflow")
        )
    ),
    TRIAL_BALANCE(
        id = "trial_balance",
        labelRes = R.string.nav_trial_balance,
        selectedIcon = Icons.Filled.Balance,
        unselectedIcon = Icons.Outlined.Balance,
        subTabs = listOf(
            BmSubTab("tb_summary", R.string.tab_tb_summary, "trialbalance"),
            BmSubTab("mapping", R.string.tab_mapping, "mapping"),
            BmSubTab("quality", R.string.tab_quality, "quality"),
            BmSubTab("import", R.string.tab_import, "import")
        )
    ),
    RATIOS(
        id = "ratios",
        labelRes = R.string.nav_ratios,
        selectedIcon = Icons.Filled.PieChart,
        unselectedIcon = Icons.Outlined.PieChart,
        subTabs = listOf(
            BmSubTab("ratios", R.string.tab_ratios, "ratios"),
            BmSubTab("workingcapital", R.string.tab_working_capital, "workingcapital")
        )
    ),
    DEBTS(
        id = "debts",
        labelRes = R.string.nav_debts,
        selectedIcon = Icons.Filled.CreditScore,
        unselectedIcon = Icons.Outlined.CreditScore,
        subTabs = listOf(
            BmSubTab("ar", R.string.tab_ar, "ar"),
            BmSubTab("ap", R.string.tab_ap, "ap"),
            BmSubTab("risk", R.string.tab_risk, "risk")
        )
    ),
    BUDGETS(
        id = "budgets",
        labelRes = R.string.nav_budgets,
        selectedIcon = Icons.Filled.Assessment,
        unselectedIcon = Icons.Outlined.Assessment,
        subTabs = listOf(
            BmSubTab("vs_budget", R.string.tab_vs_budget, "income", compareOverride = "budget"),
            BmSubTab("vs_py", R.string.tab_vs_py, "income", compareOverride = "py"),
            BmSubTab("industry", R.string.tab_industry, "industry"),
            BmSubTab("operational", R.string.tab_operational, "operational")
        )
    ),
    REPORTS(
        id = "reports",
        labelRes = R.string.nav_reports,
        selectedIcon = Icons.Filled.Description,
        unselectedIcon = Icons.Outlined.Description,
        subTabs = listOf(
            BmSubTab("execsummary", R.string.tab_exec_summary, "execsummary"),
            BmSubTab("reports", R.string.tab_report_studio, "reports"),
            BmSubTab("commentary", R.string.tab_commentary, "commentary"),
            BmSubTab("settings", R.string.tab_settings, "settings")
        )
    );

    companion object {
        fun fromEnginePage(pageId: String): Pair<BmSection, BmSubTab>? {
            for (section in entries) {
                val match = section.subTabs.firstOrNull { it.enginePageId == pageId }
                if (match != null) return section to match
            }
            return null
        }
    }
}
