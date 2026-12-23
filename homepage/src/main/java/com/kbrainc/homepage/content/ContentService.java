package com.kbrainc.homepage.content;

import com.kbrainc.homepage.common.Errors;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 수행실적, 고객사, 걸어온길, 기본 정보 */
@Service
@Transactional
class ContentService {

    private final ProjectReferenceRepository references;
    private final ClientRepository clients;
    private final CompanyHistoryRepository histories;
    private final SiteInfoRepository siteInfo;

    ContentService(ProjectReferenceRepository references, ClientRepository clients,
            CompanyHistoryRepository histories, SiteInfoRepository siteInfo) {
        this.references = references;
        this.clients = clients;
        this.histories = histories;
        this.siteInfo = siteInfo;
    }

    @Transactional(readOnly = true)
    List<ProjectReference> publicReferences(Boolean featured, String category) {
        return references.findPublic(featured, category);
    }

    @Transactional(readOnly = true)
    List<ProjectReference> references() {
        return references.findAllInOrder();
    }

    ProjectReference addReference(ProjectReference.Input input) {
        return references.save(new ProjectReference(input));
    }

    ProjectReference updateReference(Long id, ProjectReference.Input input) {
        ProjectReference reference = references.findById(id).orElseThrow(Errors::notFound);
        reference.apply(input);
        return reference;
    }

    void deleteReference(Long id) {
        references.delete(references.findById(id).orElseThrow(Errors::notFound));
    }

    @Transactional(readOnly = true)
    List<Client> publicClients() {
        return clients.findByVisibleTrueOrderBySortOrderAscIdAsc();
    }

    @Transactional(readOnly = true)
    List<Client> clients() {
        return clients.findAllByOrderBySortOrderAscIdAsc();
    }

    Client addClient(Client.Input input) {
        return clients.save(new Client(input));
    }

    Client updateClient(Long id, Client.Input input) {
        Client client = clients.findById(id).orElseThrow(Errors::notFound);
        client.apply(input);
        return client;
    }

    void deleteClient(Long id) {
        clients.delete(clients.findById(id).orElseThrow(Errors::notFound));
    }

    @Transactional(readOnly = true)
    List<CompanyHistory> histories() {
        return histories.findAllInOrder();
    }

    CompanyHistory addHistory(CompanyHistory.Input input) {
        return histories.save(new CompanyHistory(input));
    }

    CompanyHistory updateHistory(Long id, CompanyHistory.Input input) {
        CompanyHistory history = histories.findById(id).orElseThrow(Errors::notFound);
        history.apply(input);
        return history;
    }

    void deleteHistory(Long id) {
        histories.delete(histories.findById(id).orElseThrow(Errors::notFound));
    }

    @Transactional(readOnly = true)
    SiteInfo.Values siteInfo() {
        return siteInfo.findById(SiteInfo.ID).orElseThrow(Errors::notFound).values();
    }

    SiteInfo.Values updateSiteInfo(SiteInfo.Values values) {
        SiteInfo info = siteInfo.findById(SiteInfo.ID).orElseThrow(Errors::notFound);
        info.apply(values);
        return info.values();
    }
}
