package hudson.plugins.testng.TestNGProjectAction

import jenkins.model.experimentalflags.UserExperimentalFlag

f = namespace(lib.FormTagLib)
l = namespace(lib.LayoutTagLib)
t = namespace("/lib/hudson")
st = namespace("jelly:stapler")

// with the new job page and the new build page, the Trends tab of the build shows the trend (metrics-aggregation plugin)
def newJobPage = UserExperimentalFlag.getFlagValueForCurrentUser("jenkins.model.experimentalflags.NewJobPageUserExperimentalFlag")
def newBuildPage = UserExperimentalFlag.getFlagValueForCurrentUser("jenkins.model.experimentalflags.NewBuildPageUserExperimentalFlag")

if (from.graphActive && !(newJobPage == true && newBuildPage == true)) {
    div(class: "test-trend-caption") {
        text("${from.graphName}")
    }
    img(lazymap: "${from.urlName}/graphMap", alt: "[Test result trend chart]", src: "${from.urlName}/graph")
}
