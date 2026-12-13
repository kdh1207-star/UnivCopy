# 작업 규칙

- APK를 새로 빌드할 때마다(코드를 고쳐 푸시하고 CI 빌드가 성공할 때마다) 빌드된 APK 파일을 사용자에게 파일로 첨부해 보낸다.
  사용자가 "이번엔 생략"처럼 따로 말하지 않는 한 이것이 기본이다.
  - CI가 `latest` 릴리스에 `noteon.apk`를 올린다. 받는 법:
    `gh api repos/kdh1207-star/univcopy/releases/tags/latest --jq '.assets[0].id'`로 id를 얻고
    `gh api -H "Accept: application/octet-stream" repos/kdh1207-star/univcopy/releases/assets/<id> > noteon.apk`
  - 받은 파일을 사용자에게 첨부하고, 릴리스 다운로드 링크도 함께 알려 준다.
- 앱 화면 글은 한국어로 쓴다.
