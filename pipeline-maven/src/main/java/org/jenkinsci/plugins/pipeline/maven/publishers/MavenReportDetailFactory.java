package org.jenkinsci.plugins.pipeline.maven.publishers;

import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.Extension;
import hudson.model.Run;
import java.util.List;
import jenkins.model.details.Detail;
import jenkins.model.details.DetailFactory;
import org.jenkinsci.plugins.pipeline.maven.Messages;
import org.kohsuke.accmod.Restricted;
import org.kohsuke.accmod.restrictions.NoExternalUse;
import org.kohsuke.stapler.Stapler;
import org.kohsuke.stapler.StaplerRequest2;

/**
 * Shows the artifacts a build deployed in the details of the new build page, linking to its Maven report.
 */
@Extension
@Restricted(NoExternalUse.class)
@SuppressWarnings("rawtypes")
public class MavenReportDetailFactory extends DetailFactory<Run> {

    @Override
    public Class<Run> type() {
        return Run.class;
    }

    @NonNull
    @Override
    public List<? extends Detail> createFor(@NonNull Run target) {
        Run<?, ?> run = target;
        MavenReport report = run.getAction(MavenReport.class);
        if (report == null) {
            return List.of();
        }
        int deployed = report.getDeployedArtifacts().size();
        if (deployed == 0) {
            return List.of();
        }
        StaplerRequest2 request = Stapler.getCurrentRequest2();
        String contextPath = request == null ? "" : request.getContextPath();
        return List.of(
                new DeployedArtifactsDetail(run, deployed, contextPath + "/" + run.getUrl() + report.getUrlName()));
    }

    /**
     * The number of artifacts a build deployed.
     */
    @Restricted(NoExternalUse.class)
    public static class DeployedArtifactsDetail extends Detail {

        private final int count;
        private final String link;

        DeployedArtifactsDetail(@NonNull Run<?, ?> run, int count, @NonNull String link) {
            super(run);
            this.count = count;
            this.link = link;
        }

        @Override
        public String getIconClassName() {
            return "symbol-apache-maven-icon-solid plugin-oss-symbols-api";
        }

        @Override
        public String getDisplayName() {
            return Messages.report_maven_deployed_artifacts(count);
        }

        @Override
        public String getLink() {
            return link;
        }
    }
}
