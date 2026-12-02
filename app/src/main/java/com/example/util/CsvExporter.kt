package com.example.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.model.MonthlyReportRow
import java.io.File

object CsvExporter {

    fun buildPayrollCsv(rows: List<MonthlyReportRow>): String {
        val headers = listOf(
            "Month",
            "Employee Code",
            "Full Name",
            "Active",
            "Present Days",
            "Half Days",
            "Leave Days",
            "Rejected Days",
            "Month Leave Rule",
            "Paid Leave Used",
            "Unpaid Leave Days",
            "Payable Days",
            "Monthly Salary",
            "Allowances",
            "PF Deduction",
            "Gratuity Deduction",
            "Other Deductions",
            "Total Deductions",
            "Estimated Salary",
            "Adjusted Payable",
            "Net Payable",
            "Leave Balance"
        )

        val sb = StringBuilder()
        sb.appendLine(headers.joinToString(","))
        for (r in rows) {
            val escapedName = "\"${r.fullName.replace("\"", "\"\"")}\""
            val activeLabel = if (r.isActive) "Active" else "Inactive"
            val line = listOf(
                r.monthKey,
                r.employeeCode,
                escapedName,
                activeLabel,
                r.presentDays.toString(),
                r.halfDays.toString(),
                r.leaveDays.toString(),
                r.rejectedDays.toString(),
                r.holidayDays.toString(),
                r.paidLeaveUsed.toString(),
                r.unpaidLeaveDays.toString(),
                r.payableDays.toString(),
                r.monthlySalary.toString(),
                r.allowances.toString(),
                r.pfDeduction.toString(),
                r.gratuityDeduction.toString(),
                r.otherDeductions.toString(),
                r.totalDeductions.toString(),
                r.estimatedSalary.toString(),
                (r.adjustedPayable ?: r.estimatedSalary).toString(),
                r.netPayable.toString(),
                r.leaveBalance.toString()
            ).joinToString(",")
            sb.appendLine(line)
        }
        return sb.toString()
    }

    fun sharePayrollCsv(context: Context, monthKey: String, rows: List<MonthlyReportRow>) {
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeMonth = monthKey.ifBlank { TimeAndGeo.getCurrentMonthIST() }
        val file = File(exportsDir, "attendance_payroll_$safeMonth.csv")
        file.writeText(buildPayrollCsv(rows), Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "AttendDesk Payroll Report ($safeMonth)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Export Payroll CSV"))
    }
}
