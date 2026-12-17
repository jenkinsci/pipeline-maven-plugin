package org.jenkinsci.plugins.pipeline.maven.publishers;

import static org.assertj.core.api.Assertions.assertThat;

import hudson.model.Run;
import hudson.model.User;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import jenkins.model.experimentalflags.UserExperimentalFlagsProperty;
import org.htmlunit.html.DomNode;
import org.htmlunit.html.HtmlPage;
import org.jenkinsci.plugins.pipeline.maven.MavenArtifact;
import org.jenkinsci.plugins.workflow.cps.CpsFlowDefinition;
import org.jenkinsci.plugins.workflow.job.WorkflowJob;
import org.jenkinsci.plugins.workflow.job.WorkflowRun;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

@WithJenkins
class MavenReportDetailFactoryTest {

    private JenkinsRule j;

    @BeforeEach
    void setUp(JenkinsRule rule) throws Exception {
        j = rule;
        j.jenkins.setSecurityRealm(j.createDummySecurityRealm());
        User.getById("new", true)
                .addProperty(new UserExperimentalFlagsProperty(
                        Map.of("new-build-page.flag", "true", "new-job-page.flag", "true")));
        User.getById("classic", true)
                .addProperty(new UserExperimentalFlagsProperty(
                        Map.of("new-build-page.flag", "false", "new-job-page.flag", "false")));
    }

    @Test
    void deployedArtifactsAreADetailOfTheBuild() throws Exception {
        WorkflowRun b = buildWithReport(deployed("app", "jar"), deployed("app", "pom"), generated("app-tests"));

        HtmlPage page = page("new", b.getUrl());
        assertThat(legacyCards(page)).isEmpty();
        assertThat(detailTexts(page)).contains("2 deployed artifacts");
        String href = "[href$='/" + b.getUrl() + "maven']";
        DomNode link = page.querySelector("a.jenkins-details__item" + href + ", a.jenkins-card__details__item" + href);
        assertThat(link).isNotNull();
    }

    @Test
    void buildWithoutDeployedArtifactsHasNoDetail() throws Exception {
        WorkflowRun b = buildWithReport(generated("app"));

        HtmlPage page = page("new", b.getUrl());
        assertThat(legacyCards(page)).isEmpty();
        assertThat(detailTexts(page)).noneMatch(text -> text.contains("deployed artifact"));
    }

    @Test
    void newJobPageLeavesDeployedArtifactsToTheBuild() throws Exception {
        WorkflowRun b = buildWithReport(deployed("app", "jar"));

        assertThat(legacyCards(page("new", b.getParent().getUrl()))).isEmpty();
    }

    @Test
    void classicPagesKeepTheDeployedArtifacts() throws Exception {
        WorkflowRun b = buildWithReport(deployed("app", "jar"));

        assertThat(page("classic", b.getUrl()).getVisibleText())
                .contains("Deployed Artifacts")
                .contains("app-1.0.jar");
        assertThat(page("classic", b.getParent().getUrl()).getVisibleText())
                .contains("Last Deployed Artifacts")
                .contains("app-1.0.jar");
    }

    private WorkflowRun buildWithReport(MavenArtifact... artifacts) throws Exception {
        WorkflowJob p = j.createProject(WorkflowJob.class);
        p.setDefinition(new CpsFlowDefinition("", true));
        WorkflowRun b = j.buildAndAssertSuccess(p);
        b.addAction(new TestMavenReport(b, List.of(artifacts)));
        return b;
    }

    private static MavenArtifact deployed(String artifactId, String type) {
        MavenArtifact artifact = generated(artifactId);
        artifact.setType(type);
        artifact.setExtension(type);
        artifact.setRepositoryUrl("https://repo.example.com/releases/");
        return artifact;
    }

    private static MavenArtifact generated(String artifactId) {
        MavenArtifact artifact = new MavenArtifact("com.example:" + artifactId + ":jar:1.0");
        artifact.setBaseVersion("1.0");
        artifact.setExtension("jar");
        return artifact;
    }

    private HtmlPage page(String user, String url) throws Exception {
        try (JenkinsRule.WebClient wc =
                j.createWebClient().withJavaScriptEnabled(false).login(user)) {
            return wc.goTo(url);
        }
    }

    /**
     * The text of each build detail. Cores before 2.530 use {@code jenkins-card__details__item} for details.
     */
    private static List<String> detailTexts(HtmlPage page) {
        return page.querySelectorAll(".jenkins-details__item, .jenkins-card__details__item").stream()
                .map(n -> n.getTextContent().strip())
                .toList();
    }

    /**
     * The contents of the Legacy card, if there is one with any. Cores before 2.595 show the card even when it's empty.
     */
    private static List<String> legacyCards(HtmlPage page) {
        return page.querySelectorAll(".jenkins-card").stream()
                .filter(card -> card.querySelector(".jenkins-card__title")
                        .getTextContent()
                        .strip()
                        .equals("Legacy"))
                .map(card -> card.querySelector(".jenkins-card__content")
                        .getTextContent()
                        .strip())
                .filter(text -> !text.isEmpty())
                .toList();
    }

    /**
     * A report with fixed artifacts rather than ones read from the database.
     */
    public static class TestMavenReport extends MavenReport {

        private final List<MavenArtifact> artifacts;

        TestMavenReport(Run<?, ?> run, List<MavenArtifact> artifacts) {
            super(run);
            this.artifacts = artifacts;
        }

        @Override
        public synchronized Collection<MavenArtifact> getGeneratedArtifacts() {
            return artifacts;
        }
    }
}
