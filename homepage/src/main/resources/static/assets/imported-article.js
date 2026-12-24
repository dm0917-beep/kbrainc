/*
 * 데이지에서 가져온 글의 카드 펼치기, 이전/다음, 목차 이동과 현재 위치 표시를 처리한다.
 *
 * <imported-article>
 *   <template shadowrootmode="open">
 *     <link rel="stylesheet" href="{stylesheetUrl}">
 *     {bodyHtml}
 *   </template>
 * </imported-article>
 */
(function () {
	'use strict';

	var CLOSED = ['ring-1', 'ring-transparent', 'hover:ring-zinc-300'];
	var OPENED = ['ring-2', 'ring-ink'];
	var CURRENT = ['border-ink', 'font-semibold', 'text-ink'];
	var NOT_CURRENT = ['border-transparent', 'text-zinc-500', 'hover:text-ink'];

	function swapClasses(element, remove, add) {
		element.classList.remove.apply(element.classList, remove);
		element.classList.add.apply(element.classList, add);
	}

	function linkedId(link) {
		return decodeURIComponent(link.getAttribute('href').slice(1));
	}

	class ImportedArticle extends HTMLElement {
		connectedCallback() {
			if (this.panels || !this.shadowRoot) return;
			var root = this.shadowRoot;
			this.panels = Array.from(root.querySelectorAll('article[id][hidden]'));
			this.cards = Array.from(root.querySelectorAll('button[aria-controls][data-open]'));
			this.allButton = root.querySelector('button[data-open-all]');
			this.tocLinks = Array.from(root.querySelectorAll('aside a[href^="#"]'));
			root.addEventListener('click', this.onClick.bind(this));
			this.onScroll = this.markCurrent.bind(this);
			window.addEventListener('scroll', this.onScroll, { passive: true });
			this.markCurrent();
		}

		disconnectedCallback() {
			window.removeEventListener('scroll', this.onScroll);
		}

		/** 화면 위쪽 30% 선을 지난 마지막 제목을 목차에 표시한다. */
		markCurrent() {
			var root = this.shadowRoot;
			var current = this.tocLinks[0];
			this.tocLinks.forEach(function (link) {
				var target = root.getElementById(linkedId(link));
				if (target && !target.hidden && target.getBoundingClientRect().top < window.innerHeight * 0.3) current = link;
			});
			this.tocLinks.forEach(function (link) {
				swapClasses(link, link === current ? NOT_CURRENT : CURRENT, link === current ? CURRENT : NOT_CURRENT);
			});
		}

		onClick(event) {
			var button = event.target.closest('button');
			if (button === this.allButton && button) {
				var openAll = !this.allOpened;
				this.show(openAll ? this.panels : [], openAll);
				return;
			}
			if (button && button.dataset.open) {
				var panel = this.panel(button.dataset.open);
				var closing = this.cards.includes(button) && button.getAttribute('aria-expanded') === 'true';
				this.show(closing ? [] : [panel], false);
				if (!closing) panel.scrollIntoView({ behavior: 'smooth' });
				return;
			}
			// 브라우저의 # 이동은 Shadow DOM 안을 찾지 못하므로 직접 옮긴다.
			var link = event.target.closest('a[href^="#"]');
			if (link) {
				event.preventDefault();
				var id = linkedId(link);
				var panel = this.panel(id);
				if (panel) this.show([panel], false);
				var target = this.shadowRoot.getElementById(id);
				if (target) target.scrollIntoView({ behavior: 'smooth' });
			}
		}

		panel(id) {
			return this.panels.find(function (panel) { return panel.id === id; });
		}

		show(opened, all) {
			this.allOpened = all;
			this.panels.forEach(function (panel) { panel.hidden = !opened.includes(panel); });
			this.cards.forEach(function (card) {
				var open = !all && opened.some(function (panel) { return panel.id === card.dataset.open; });
				card.setAttribute('aria-expanded', String(open));
				swapClasses(card, open ? CLOSED : OPENED, open ? OPENED : CLOSED);
				var label = card.querySelector('span + span');
				if (label) label.textContent = open ? '펼침' : '눌러서 본문 보기';
			});
			this.markCurrent();
			if (this.allButton) this.allButton.textContent = all ? '카드로 접기' : '전체 펼쳐 읽기';
		}
	}

	customElements.define('imported-article', ImportedArticle);
})();
