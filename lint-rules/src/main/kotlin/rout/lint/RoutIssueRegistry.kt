package rout.lint

import com.android.tools.lint.client.api.IssueRegistry
import com.android.tools.lint.client.api.Vendor
import com.android.tools.lint.detector.api.CURRENT_API
import com.android.tools.lint.detector.api.Issue
import rout.lint.detectors.BuildScriptDetector
import rout.lint.detectors.ContentDetector
import rout.lint.detectors.DateTimeDetector
import rout.lint.detectors.FlowDetector
import rout.lint.detectors.IconDetector
import rout.lint.detectors.JsonDetector
import rout.lint.detectors.JsoupDetector
import rout.lint.detectors.KotlinIdiomDetector
import rout.lint.detectors.NetworkDetector
import rout.lint.detectors.SourceDetector

class RoutIssueRegistry : IssueRegistry() {
    override val issues: List<Issue> =
        NetworkDetector.ISSUES +
            JsonDetector.ISSUES +
            JsoupDetector.ISSUES +
            DateTimeDetector.ISSUES +
            KotlinIdiomDetector.ISSUES +
            SourceDetector.ISSUES +
            FlowDetector.ISSUES +
            ContentDetector.ISSUES +
            BuildScriptDetector.ISSUES +
            IconDetector.ISSUES

    override val api: Int = CURRENT_API

    override val minApi: Int = 14

    override val vendor: Vendor = Vendor(
        vendorName = "Rout",
        identifier = "rout-lint-rules",
        feedbackUrl = "https://github.com/IfanID/rout-ext-source/issues",
    )
}
