# 이벤트 공유 저장소 설정 예제

이 파일들은 적용하지 않은 템플릿이다. 실제 주소·서비스 이름·권한을 확인한 운영자가 수정하고 적용한다.

1. Oracle 호스트의 Oracle 설치/데이터파일과 관계없는 전용 폴더를 선택한다. 예: `/srv/event-files`.
2. 기존 NFSv4 export와 충돌하지 않는지 확인한다. `fsid=0` 예제는 이 전용 폴더를 NFSv4 루트로 내보내고 클라이언트는 `DB_PRIVATE_HOST:/`를 연결하는 구성이며, 기존 export 루트가 있으면 관리자가 실제 하위 경로에 맞게 두 fstab도 함께 조정한다.
3. `exports.example`의 두 클라이언트 자리에 각각 관리자·쇼핑몰 서버의 사설 주소를 넣는다. 공개 인터넷 전체에 export하지 않는다. NFS 접근은 해당 사설 클라이언트로 한정한다.
4. 관리자 Tomcat UID와 공유 파일 GID, 쇼핑몰 Tomcat의 그룹 권한, NFS id mapping을 대조한다. `root_squash`는 유지한다. Oracle 프로세스 계정으로 파일을 저장할 필요는 없다.
5. 공유 루트 자체는 운영자 소유로 두어 Tomcat이 교체하지 못하게 한다. internal은 가짜 실습 파일만 두고 앱에는 읽기만 허용한다. 전용 폴더와 `uploads`, `internal`의 소유권을 운영자가 준비한다. 관리자 앱 계정은 uploads에 생성/삭제 가능, 쇼핑몰은 전체에서 읽기만 가능해야 한다. 예를 들어 공유 그룹과 일치하는 GID, 디렉터리 2750/그룹 접근, 관리자 소유, 파일 0640 및 알맞은 umask를 조합한다. 실제 디렉터리 생성 주체별 권한은 운영자가 확인한다.
6. 양쪽 fstab 템플릿을 각각 확인하여 연결한다. 쇼핑몰은 서버 export와 클라이언트 mount 양쪽 모두 ro여야 한다.
7. 두 서버에서 운영자가 `findmnt -T /mnt/event-files` 등으로 NFS 유형·원격 서버·export·rw/ro 옵션을 대조한다. 같은 문자열의 로컬 폴더를 만들었다고 공유된 것은 아니다.
8. 기존 설정을 보존하며 Tomcat JVM에 setenv 예제의 시스템 속성을 추가한다. 설치 방식에 따라 systemd 환경 설정을 사용하는 경우 실제 서비스의 JVM 옵션 주입 방법을 확인한다.
9. systemd 사용 시 서비스 이름에 맞는 mount 의존성을 검토한다. 재부팅·mount 해제·NFS 장애 시 동작은 사용자가 확인한다.

저장 모드 JVM 옵션이 없으면 Windows는 local, Linux 등 비Windows는 nfs를 사용한다. 명시적 stu.event.storage.mode 값은 OS 기본값보다 우선한다. root 설정은 양쪽 모두 필수다. nfs 모드는 실제 FileStore가 nfs/nfs4가 아니면 거부하며 장애 시 local로 대체하지 않는다. NFS 다운로드에는 Linux/JDK의 SecureDirectoryStream 지원이 필요하다.

hard NFS는 장애 중 I/O가 대기할 수 있다. 애플리케이션이 즉시 오류를 반환한다고 보장하지 않는다. mount 의존성과 JVM 검사만으로 원격 서버 동일성·네트워크 건전성이 보장되는 것도 아니다. 운영자가 mount와 UID/GID를 직접 확인해야 한다.

`noexec`는 이 마운트에서의 직접 실행 제한이며 다운로드 응답이나 파일 읽기 권한을 대신하지 않는다. 실제 NFS 설치·mount·방화벽·서버 설정은 이번 작업에서 수행하지 않았다.

실습 파일 준비와 적용/복구 순서는 [기능 문서](../../docs/event-shared-files-lab.md)를 따른다.


## Windows Eclipse 로컬 개발

1. 파일 탐색기에서 테스트 전용 폴더를 만든다. 예: D:/event-files-local. 이번 코드 수정에서는 실제 첨부 폴더나 실습 파일을 만들지 않았다.
2. Eclipse Servers에서 관리자 Tomcat을 더블클릭하고 Open launch configuration → Arguments → VM arguments에 다음 값을 넣는다. Windows에서는 mode=local이 기본값이므로 root만 전달되어도 된다. 아래처럼 명시해도 되며 기존 다른 옵션은 유지한다.

    -Dstu.event.storage.mode=local
    -Dstu.event.storage.root=D:/event-files-local

3. 같은 PC의 쇼핑몰 Tomcat에도 동일한 두 옵션을 넣는다. 두 WAR가 한 Tomcat이면 해당 JVM에 한 번 넣으면 된다.
4. Tomcat을 완전히 정지한 뒤 다시 실행한다. 첨부를 다시 선택해 등록한다.
5. 실제 파일은 지정 폴더/uploads/events/이벤트번호/첨부번호/원본이름에 생긴다.

폴더가 존재해야 하고 Tomcat 실행 계정에 쓰기·읽기 권한이 있어야 한다. 설정 누락/잘못된 모드/NFS 미연결은 구분된 고정 안내를 표시한다. 기타 I/O 오류는 경로·스택을 노출하지 않는 저장 실패 안내를 사용한다. 요청 파라미터로 저장 모드를 바꿀 수 없다.

local 모드는 원본을 PC 디스크에 저장한다. 공통 Oracle DB에 메타데이터를 넣어도 AWS 서버가 PC 파일을 읽을 수는 없다. 서로 다른 Linux EC2에서는 기본 nfs 모드와 실제 공유 연결을 사용한다.

로컬 다운로드도 같은 상대 경로 계약과 루트 경계 검사를 적용한다. Windows에서 제공하지 않는 SecureDirectoryStream 대신 실제 경로·파일 속성 확인과 NOFOLLOW_LINKS 읽기 채널을 사용한다. OS의 비신뢰 사용자가 파일/디렉터리를 동시에 교체하는 모든 경합까지 차단한다고 보장하지 않으므로 개발자가 관리하는 테스트 전용 폴더를 사용한다. 기본 NFS 경로의 핸들 기반 처리는 유지한다.

이 옵션은 저장소 선택이며 다운로드 실습 동작의 활성화 토글이 아니다. local에서도 uploads 경계 검사 누락과 전체 저장 루트 경계는 같은 계약이다.

서버 적용 시 local 옵션을 제거하고 stu.event.storage.mode=nfs(또는 기본값) 및 실제 NFS root를 지정한다. 로컬 원본은 자동 이전하거나 삭제하지 않는다. 실제 Eclipse 개인 설정은 수정하지 않았다. 빌드·실행·DB·업로드/다운로드 확인도 하지 않았다.


## 설정 적용이 계속 실패하는 경우

Tomcat 시작 시 현재 코드가 로딩되면 다음 형식의 INFO 로그가 출력된다. 실제 경로·JVM 전체 옵션·자격 증명은 출력하지 않는다.

    [EventStorage:config-v3] mode=local, modeSource=JVM, rootConfigured=true

- mode=local, modeSource=OS-default: Windows JVM이므로 local 기본값이 적용되었다.
- mode=nfs, modeSource=OS-default: 비Windows JVM의 nfs 기본값이 적용되었다.
- mode=nfs, modeSource=JVM: 해당 JVM이 nfs 값을 받았다. 같은 속성의 중복 옵션과 실제 실행 Tomcat 구성을 확인한다.
- mode=local, rootConfigured=false: 모드는 맞지만 root 옵션이 없다.
- mode=invalid: 지원하지 않는 모드 값이다. 양끝 공백은 제거하지만 local/nfs의 소문자 계약은 유지한다.
- mode=local, rootConfigured=true: 모드/root 옵션이 전달되었다. 폴더 존재·절대 경로·읽기/쓰기 권한은 이 로그만으로 검증된 것이 아니다.
- 위 config-v3 로그 없이 config-v2 또는 예전 NFS 문구만 보임: 예전 common 클래스가 배포되어 있거나 다른 Tomcat/로그를 보고 있을 가능성이 있다. 이것만으로 원인을 확정하지 않는다.

Open launch configuration의 VM arguments에 옵션을 넣은 실제 Tomcat과 브라우저 URL의 포트를 대조한다. 기존 옵션을 보존하면서 동일 속성의 상충 값만 정리한다. Stop/Start가 필요하고 Publish만으로 JVM 옵션이 바뀌지는 않는다. 코드 변경도 실행 배포본에 반영되어야 새 안내가 나온다.

이번 후속 작업에서도 실행 서버의 JVM/프로세스를 조사하거나 빌드·서버 실행·DB·업로드 검증을 하지 않았다. 개인 Eclipse 설정이나 실제 저장 폴더를 수정하지 않았다.


## 이번 로컬 기본값 변경의 범위

사용자가 mode=nfs, modeSource=default, rootConfigured=true 로그를 제공했다. 이 로그는 기존 실행 JVM에 root는 전달되었지만 mode 옵션은 없었음을 의미한다. Windows 사용자의 로컬 실행을 지원하기 위해 모드 미지정 시 OS 기본값을 적용하도록 변경했다. 실제 실행 JVM을 도구로 조사한 것은 아니다.

저장 경로는 계속 root 설정을 사용하며 기본 경로/폴더 생성/로컬 파일 이동을 추가하지 않았다. 명시적 nfs 값은 Windows에서도 유지한다. Linux의 NFS 실패가 local 저장으로 바뀌지 않는다. 파일 다운로드의 상대 경로 실습 동작·공유 전체 경계·DB 계약·인증·등록·삭제는 변경하지 않았다.

Windows에서 최신 코드로 재시작하면 mode 옵션 없이도 다음 로그가 예상된다. 경로 존재와 읽기·쓰기 권한은 별도 사용자 확인 사항이다.

    [EventStorage:config-v3] mode=local, modeSource=OS-default, rootConfigured=true

코드 읽기와 diff만 확인했고 빌드·실행·DB·파일 업로드/다운로드는 수행하지 않았다.
