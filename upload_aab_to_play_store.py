import os
import sys
from google.oauth2 import service_account
from googleapiclient.discovery import build
from googleapiclient.http import MediaFileUpload

PACKAGE_NAME = 'com.gpsspy.gpstracker'
DEFAULT_AAB_PATH = os.path.join('app', 'build', 'outputs', 'bundle', 'release', 'app-release.aab')

def main():
    key_file = sys.argv[1] if len(sys.argv) > 1 else os.environ.get('PLAY_CONSOLE_KEY_FILE', '')
    aab_path = sys.argv[2] if len(sys.argv) > 2 else os.environ.get('AAB_PATH', DEFAULT_AAB_PATH)
    release_name = os.environ.get('RELEASE_NAME')

    if not key_file or not os.path.exists(key_file):
        print("Set PLAY_CONSOLE_KEY_FILE or pass key path as the first argument.")
        return
    if not os.path.exists(aab_path):
        print(f"AAB file {aab_path} not found!")
        return

    credentials = service_account.Credentials.from_service_account_file(
        key_file, scopes=['https://www.googleapis.com/auth/androidpublisher']
    )
    service = build('androidpublisher', 'v3', credentials=credentials)
    
    try:
        print("Creating edit...")
        edit_request = service.edits().insert(body={}, packageName=PACKAGE_NAME)
        edit = edit_request.execute()
        edit_id = edit['id']
        
        print(f"Uploading AAB: {aab_path} ...")
        media = MediaFileUpload(aab_path, mimetype='application/octet-stream')
        bundle_response = service.edits().bundles().upload(
            packageName=PACKAGE_NAME,
            editId=edit_id,
            media_body=media
        ).execute()
        
        version_code = bundle_response['versionCode']
        print(f"Successfully uploaded AAB with version code: {version_code}")
        
        print(f"Assigning AAB to internal track...")
        track_body = {
            'releases': [{
                'name': release_name or f"internal-{version_code}",
                'versionCodes': [str(version_code)],
                'status': 'completed'
            }]
        }
        
        service.edits().tracks().update(
            packageName=PACKAGE_NAME,
            editId=edit_id,
            track='internal',
            body=track_body
        ).execute()
        
        print("Committing edit...")
        service.edits().commit(packageName=PACKAGE_NAME, editId=edit_id, changesNotSentForReview=True).execute()
        print("Local AAB upload and track assignment completed successfully!")
        
    except Exception as e:
        print(f"Error occurred: {e}")

if __name__ == '__main__':
    main()
